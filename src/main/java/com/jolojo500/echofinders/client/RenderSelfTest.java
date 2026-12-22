package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.block.ModBlocks;
import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

import java.util.List;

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
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        ItemStack plain = new ItemStack(ModItems.ECHO_FINDER.get());
        ItemStack pinged = plain.copy();
        pinged.set(ModDataComponents.ECHO_PING, new EchoPing(List.of(
                new BlockPos(0, 0, 20), new BlockPos(20, 10, 0), new BlockPos(-10, -10, -10), new BlockPos(0, 0, -39)), 0L, 1_000_000));

        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xFF303030);
        graphics.pose().pushMatrix();
        graphics.pose().scale(8.0F, 8.0F);
        graphics.item(plain, 2, 2);
        graphics.item(pinged, 22, 2);
        graphics.pose().popMatrix();
        graphics.item(plain, 16, 180);
        graphics.item(pinged, 40, 180);
        graphics.item(new ItemStack(Items.COMPASS), 64, 180);
        graphics.item(new ItemStack(ModItems.MALEKIUM_PICKAXE.get()), 88, 180);
        graphics.item(new ItemStack(ModItems.MALEKIUM_HELMET.get()), 112, 180);
        graphics.item(new ItemStack(ModBlocks.MALEKIUM_ORE_BLOCK.get()), 136, 180);

        if (++frames == 40) {
            save("selftest.png", false);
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
