package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.menu.EchoCalibratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Echo Calibrator's screen. The slots and the items in them are drawn by the game from the menu; this class
 * only draws the background picture and the progress waves on top of it.
 */
public class EchoCalibratorScreen extends AbstractContainerScreen<EchoCalibratorMenu> {
    /** 256x256: the 176x166 panel in the top-left corner, and the lit progress waves at (176, 0). */
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(EchoFindersMod.MODID, "textures/gui/echo_calibrator.png");
    private static final int WAVES_X = 79;
    private static final int WAVES_Y = 34;
    private static final int WAVES_WIDTH = 24;
    private static final int WAVES_HEIGHT = 17;

    public EchoCalibratorScreen(EchoCalibratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // The lit waves are drawn over the unlit ones, from the left, as wide as the tuning is far.
        int lit = Mth.ceil(menu.progress() * WAVES_WIDTH);
        graphics.blit(TEXTURE, leftPos + WAVES_X, topPos + WAVES_Y, 176, 0, lit, WAVES_HEIGHT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
