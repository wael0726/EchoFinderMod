package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.block.ModBlocks;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** CI only: records one frame per tick of a real ping in a real world, then a left-hand still, then quits. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class RenderSelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("echofinders.selftest");
    private static final int SETUP = 100;
    private static final int RECORD_FROM = 300;
    private static final int PING = 320;
    private static final int TURN_FROM = PING + 70;
    private static final int TURN_TO = PING + 130;
    private static final int RECORD_TO = PING + 215;
    private static final int LEFT_SETUP = RECORD_TO + 5;
    private static final int LEFT_SHOT = LEFT_SETUP + 60;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();

    private static int titleFrames;
    private static int state;
    private static int ticks;
    private static int frame;

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || state != 0 || minecraft.gui.overlay() != null) {
            return;
        }
        if (++titleFrames == 30) {
            minecraft.options.pauseOnLostFocus = false;
            minecraft.options.renderDistance().set(6);
            try {
                Object tutorial = minecraft.getTutorial();
                tutorial.getClass().getMethod("setStep", TutorialSteps.class).invoke(tutorial, TutorialSteps.NONE);
            } catch (ReflectiveOperationException e) {
                EchoFindersMod.LOGGER.warn("selftest: could not switch the tutorial off", e);
            }
            state = 1;
            minecraft.createWorldOpenFlows().createFreshLevel("selftest",
                    new LevelSettings("selftest", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(12345L, false, false), WorldPresets::createNormalWorldDimensions, minecraft.gui.screen());
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) throws Exception {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || state == 0 || minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (minecraft.gui.screen() != null) {
            minecraft.gui.setScreen(null);
        }
        ticks++;
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (ticks == SETUP) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0.0F, 12.0F);
                BlockPos origin = player.blockPosition();
                BlockState ore = ModBlocks.MALEKIUM_ORE_BLOCK.get().defaultBlockState();
                BlockState deepslate = ModBlocks.MALEKIUM_DEEPSLATE_BLOCK.get().defaultBlockState();
                level.setBlockAndUpdate(origin.offset(0, 1, 8), ore);
                level.setBlockAndUpdate(origin.offset(2, 0, 31), ore);
                level.setBlockAndUpdate(origin.offset(-20, 10, 0), ore);
                level.setBlockAndUpdate(origin.offset(26, 1, 12), ore);
                level.setBlockAndUpdate(origin.offset(12, -10, -12), deepslate);
                level.setBlockAndUpdate(origin.offset(-9, -7, 22), deepslate);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ECHO_FINDER.get()));
            });
        }
        if (ticks == PING) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getMainHandItem().getItem().use(player.level(), player, InteractionHand.MAIN_HAND);
            });
        }
        if (ticks >= TURN_FROM && ticks < TURN_TO) {
            minecraft.player.setYRot(minecraft.player.getYRot() + 90.0F / (TURN_TO - TURN_FROM));
        }
        if (ticks >= RECORD_FROM && ticks < RECORD_TO) {
            Path frames = minecraft.gameDirectory.toPath().resolve("frames");
            Files.createDirectories(frames);
            write(frames.resolve(String.format("f%04d.png", frame++)), false);
        }
        if (ticks == LEFT_SETUP) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ItemStack stack = new ItemStack(ModItems.ECHO_FINDER.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.OFF_HAND, stack);
                stack.getItem().use(player.level(), player, InteractionHand.OFF_HAND);
            });
        }
        if (ticks == LEFT_SHOT) {
            write(minecraft.gameDirectory.toPath().resolve("left_hand.png"), true);
        }
    }

    private static void write(Path file, boolean thenStop) {
        Minecraft minecraft = Minecraft.getInstance();
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            WRITER.execute(() -> {
                try (image) {
                    image.writeToFile(file);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            if (thenStop) {
                WRITER.shutdown();
                try {
                    WRITER.awaitTermination(2, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                minecraft.stop();
            }
        });
    }
}
