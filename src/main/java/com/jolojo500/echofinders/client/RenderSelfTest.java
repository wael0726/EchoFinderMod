package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.block.ModBlocks;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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


/** CI only: screenshots the finder in a GUI, then in a real world after a real ping, then quits. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class RenderSelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("echofinders.selftest");
    private static int frames;
    private static int state;
    private static int ticks;

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || state != 0 || minecraft.gui.overlay() != null) {
            return;
        }
        if (++frames == 40) {
            minecraft.options.pauseOnLostFocus = false;
            state = 1;
            minecraft.createWorldOpenFlows().createFreshLevel("selftest",
                    new LevelSettings("selftest", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(12345L, false, false), WorldPresets::createNormalWorldDimensions, minecraft.gui.screen());
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || state == 0 || minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (minecraft.gui.screen() != null) {
            minecraft.gui.setScreen(null);
        }
        ticks++;
        if (state == 1 && ticks == 100) {
            state = 2;
            IntegratedServer server = minecraft.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0.0F, 15.0F);
                BlockPos origin = player.blockPosition();
                BlockState ore = ModBlocks.MALEKIUM_ORE_BLOCK.get().defaultBlockState();
                level.setBlockAndUpdate(origin.offset(0, 0, 15), ore);
                level.setBlockAndUpdate(origin.offset(-20, 10, 0), ore);
                level.setBlockAndUpdate(origin.offset(12, -10, -12), ModBlocks.MALEKIUM_DEEPSLATE_BLOCK.get().defaultBlockState());
                ItemStack stack = new ItemStack(ModItems.ECHO_FINDER.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COMPASS));
                stack.getItem().use(level, player, InteractionHand.MAIN_HAND);
            });
        }
        if (state == 2 && ticks == 160) {
            state = 3;
            save("selftest_world.png", true);
        }
    }

    private static void save(String name, boolean thenStop) {
        Minecraft minecraft = Minecraft.getInstance();
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(minecraft.gameDirectory.toPath().resolve(name));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            if (thenStop) {
                minecraft.stop();
            }
        });
    }
}
