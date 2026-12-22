package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.ModItems;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.List;

/** CI only: draws the finder on whatever screen is open, saves a screenshot and quits. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class RenderSelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("echofinders.selftest");
    private static int frames;

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || minecraft.getOverlay() != null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        ItemStack plain = new ItemStack(ModItems.ECHO_FINDER.get());
        ItemStack pinged = plain.copy();
        pinged.set(ModDataComponents.ECHO_PING, new EchoPing(List.of(
                new BlockPos(0, 0, 20), new BlockPos(20, 10, 0), new BlockPos(-10, -10, -10), new BlockPos(0, 0, -39)), 0L, 1_000_000));

        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xFF303030);
        graphics.pose().pushPose();
        graphics.pose().scale(8.0F, 8.0F, 1.0F);
        graphics.renderItem(plain, 2, 2);
        graphics.renderItem(pinged, 22, 2);
        graphics.pose().popPose();
        graphics.renderItem(plain, 16, 180);
        graphics.renderItem(pinged, 40, 180);
        graphics.renderItem(new ItemStack(Items.COMPASS), 64, 180);
        graphics.flush();

        if (++frames == 30) {
            try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
                image.writeToFile(minecraft.gameDirectory.toPath().resolve("selftest.png"));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            minecraft.stop();
        }
    }
}
