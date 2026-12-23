package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Draws the Echo Finder in first person the way the game draws a map held in one hand: the player's arm, with the
 * finder in front of it.
 * <p>
 * The game only draws the arm for an empty hand and for maps, and the map case is hardcoded in the hand renderer
 * for the vanilla map item, so it cannot be reused by extending a class. What NeoForge offers instead is
 * {@link RenderHandEvent}, fired once per hand just before the held item is drawn. This class cancels it for the
 * finder and draws both parts itself.
 * <p>
 * Both parts are drawn by hand (and not just the arm) because of the left-click swing: the normal item swing tips
 * the item 80 degrees forward, which pulls the dial away from the arm. A map swings more gently, and its arm and
 * map moves are made to go together, so those are the moves used here.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class EchoFinderHand {
    /**
     * Where the dial's centre sits relative to the hand, in blocks. This is the first-person "translation" of
     * {@code models/item/echofinder_dial.json} divided by 16; keep the two in step. The swing turns the dial around
     * this point.
     */
    private static final float DIAL_X = -0.45F / 16.0F;
    private static final float DIAL_Y = 6.0F / 16.0F;
    private static final float DIAL_Z = 1.12F / 16.0F;

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        if (player == null || !event.getItemStack().is(ModItems.ECHO_FINDER.get())) {
            return;
        }
        // Looking through a spyglass or spinning with a riptide trident: leave it to the game.
        if (player.isScoping() || player.isAutoSpinAttack()) {
            return;
        }
        event.setCanceled(true);

        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        // Everything below is written for the right arm; the left arm is its mirror image.
        float side = right ? 1.0F : -1.0F;
        // How far the hand is lowered: 0 when equipped, down out of view while switching items and for a moment
        // after a right-click.
        float lowered = event.getEquipProgress() * -0.6F;
        // 0..1 over a left-click swing; the three curves below are the game's own.
        float swing = event.getSwingProgress();
        float swingRoot = Mth.sqrt(swing);
        float swingOut = Mth.sin(swingRoot * Mth.PI);
        float swingUpDown = Mth.sin(swingRoot * Mth.TWO_PI);
        float swingForward = Mth.sin(swing * Mth.PI);
        PoseStack pose = event.getPoseStack();

        // 1. The arm, placed as for a map held in one hand (ItemInHandRenderer#renderOneHandedMap, #renderPlayerArm).
        if (!player.isInvisible()) {
            pose.pushPose();
            pose.translate(side * 0.125F, -0.125F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 10.0F));
            pose.translate(side * (-0.3F * swingOut + 0.64F), 0.4F * swingUpDown - 0.6F + lowered, -0.4F * swingForward - 0.72F);
            pose.mulPose(Axis.YP.rotationDegrees(side * 45.0F));
            pose.mulPose(Axis.YP.rotationDegrees(side * swingOut * 70.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(side * Mth.sin(swing * swing * Mth.PI) * -20.0F));
            pose.translate(side * -1.0F, 3.6F, 3.5F);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 120.0F));
            pose.mulPose(Axis.XP.rotationDegrees(200.0F));
            pose.mulPose(Axis.YP.rotationDegrees(side * -135.0F));
            pose.translate(side * 5.6F, 0.0F, 0.0F);
            PlayerRenderer renderer = (PlayerRenderer) minecraft.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
            if (right) {
                renderer.renderRightHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            } else {
                renderer.renderLeftHand(pose, event.getMultiBufferSource(), event.getPackedLight(), player);
            }
            pose.popPose();
        }

        // 2. The finder. Without a swing this is exactly where the game would have drawn it (the hand position,
        //    then the model's own first-person transform inside renderItem). During a swing it moves and tilts
        //    around the dial's centre the way a one-handed map does.
        pose.pushPose();
        pose.translate(side * 0.56F, -0.52F + lowered, -0.72F);
        pose.translate(side * DIAL_X, DIAL_Y, DIAL_Z);
        pose.translate(side * -0.5F * swingOut, 0.4F * swingUpDown - 0.3F * swingOut, -0.3F * swingForward);
        pose.mulPose(Axis.XP.rotationDegrees(swingOut * -45.0F));
        pose.mulPose(Axis.YP.rotationDegrees(side * swingOut * -30.0F));
        pose.translate(side * -DIAL_X, -DIAL_Y, -DIAL_Z);
        minecraft.gameRenderer.itemInHandRenderer.renderItem(player, event.getItemStack(),
                right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                !right, pose, event.getMultiBufferSource(), event.getPackedLight());
        pose.popPose();
    }
}
