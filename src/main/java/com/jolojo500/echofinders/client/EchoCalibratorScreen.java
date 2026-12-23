package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.menu.EchoCalibratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Echo Calibrator's screen. The slots, the items in them, the labels and the tooltips are drawn by the game
 * from the menu; this class only draws the background picture and the progress waves on top of it.
 */
public class EchoCalibratorScreen extends AbstractContainerScreen<EchoCalibratorMenu> {
    /** 256x256: the 176x166 panel in the top-left corner, and the lit progress waves at (176, 0). */
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, "textures/gui/echo_calibrator.png");
    private static final int TEXTURE_SIZE = 256;
    private static final int WAVES_X = 79;
    private static final int WAVES_Y = 34;
    private static final int WAVES_WIDTH = 24;
    private static final int WAVES_HEIGHT = 17;

    public EchoCalibratorScreen(EchoCalibratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        // blit(how to draw, picture, x, y, left and top of the part to take, its width and height, size of the picture)
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0.0F, 0.0F, imageWidth, imageHeight, TEXTURE_SIZE, TEXTURE_SIZE);
        // The lit waves are drawn over the unlit ones, from the left, as wide as the tuning is far.
        int lit = Mth.ceil(menu.progress() * WAVES_WIDTH);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + WAVES_X, topPos + WAVES_Y, 176.0F, 0.0F, lit, WAVES_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
    }
}
