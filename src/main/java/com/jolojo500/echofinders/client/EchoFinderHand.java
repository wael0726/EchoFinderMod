package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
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
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class EchoFinderHand {
    private static final float PI = (float) Math.PI;
    /**
     * Where the dial's centre sits relative to the hand, in blocks. This is the first-person "translation" of
     * {@code models/item/echofinder.json} divided by 16; keep the two in step. The swing turns the dial around
     * this point.
     */
    private static final float DIAL_X = -0.45F / 16.0F;
    private static final float DIAL_Y = 6.0F / 16.0F;
    private static final float DIAL_Z = 1.12F / 16.0F;

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !event.getItemStack().is(ModItems.ECHO_FINDER.get())) {
            return;
        }
        // Looking through a spyglass or spinning with a riptide trident: leave it to the game.
        if (player.isScoping() || player.isAutoSpinAttack()) {
            return;
        }
        event.setCanceled(true);

        boolean mainHand = event.getHand() == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        // Everything below is written for the right arm; the left arm is its mirror image.
        float side = right ? 1.0F : -1.0F;
        // How far the hand is lowered: 0 when equipped, down out of view while switching items and for a moment
        // after a right-click.
        float lowered = event.getEquipProgress() * -0.6F;
        // 0..1 over a left-click swing; the three curves below are the game's own.
        float swing = event.getSwingProgress();
        float swingRoot = Mth.sqrt(swing);
        float swingOut = Mth.sin(swingRoot * PI);
        float swingUpDown = Mth.sin(swingRoot * PI * 2.0F);
        float swingForward = Mth.sin(swing * PI);
        PoseStack pose = event.getPoseStack();

        // 1. The arm, placed as for a map held in one hand (renderOneHandedMap and renderPlayerArm in
        //    FirstPersonHandsAndItemsRenderer).
        AvatarRenderState avatar = event.getPlayerState().avatarRenderState;
        if (avatar != null && !avatar.isInvisible) {
            pose.pushPose();
            pose.translate(side * 0.125F, -0.125F, 0.0F);
            pose.rotateDegrees(Axis.ZP, side * 10.0F);
            pose.translate(side * (-0.3F * swingOut + 0.64F), 0.4F * swingUpDown - 0.6F + lowered, -0.4F * swingForward - 0.72F);
            pose.rotateDegrees(Axis.YP, side * 45.0F);
            pose.rotateDegrees(Axis.YP, side * swingOut * 70.0F);
            pose.rotateDegrees(Axis.ZP, side * Mth.sin(swing * swing * PI) * -20.0F);
            pose.translate(side * -1.0F, 3.6F, 3.5F);
            pose.rotateDegrees(Axis.ZP, side * 120.0F);
            pose.rotateDegrees(Axis.XP, 200.0F);
            pose.rotateDegrees(Axis.YP, side * -135.0F);
            pose.translate(side * 5.6F, 0.0F, 0.0F);
            AvatarRenderer<?> renderer = minecraft.getEntityRenderDispatcher().getRenderer(avatar);
            Identifier skin = avatar.skin.body().texturePath();
            if (right) {
                renderer.renderRightHand(pose, event.getSubmitNodeCollector(), event.getPackedLight(), skin, avatar.showRightSleeve);
            } else {
                renderer.renderLeftHand(pose, event.getSubmitNodeCollector(), event.getPackedLight(), skin, avatar.showLeftSleeve);
            }
            pose.popPose();
        }

        // 2. The finder. Without a swing this is exactly where the game would have drawn it (the hand position,
        //    then the model's own first-person transform inside submit). During a swing it moves and tilts around
        //    the dial's centre the way a one-handed map does.
        FirstPersonHandsAndItemsRenderState hands = event.getPlayerState().firstPersonHandsAndItems;
        ItemStackRenderState finder = mainHand ? hands.mainHandRenderState : hands.offHandRenderState;
        pose.pushPose();
        pose.translate(side * 0.56F, -0.52F + lowered, -0.72F);
        pose.translate(side * DIAL_X, DIAL_Y, DIAL_Z);
        pose.translate(side * -0.5F * swingOut, 0.4F * swingUpDown - 0.3F * swingOut, -0.3F * swingForward);
        pose.rotateDegrees(Axis.XP, swingOut * -45.0F);
        pose.rotateDegrees(Axis.YP, side * swingOut * -30.0F);
        pose.translate(side * -DIAL_X, -DIAL_Y, -DIAL_Z);
        finder.submit(pose, event.getSubmitNodeCollector(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
