package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Draws the player's arm behind the Echo Finder in first person, the way the game does for a map.
 * <p>
 * The game only draws the arm for an empty hand and for maps, and the map case is hardcoded in the hand renderer
 * for the vanilla map item, so it cannot be reused by extending a class. What NeoForge offers instead is
 * {@link RenderHandEvent}, fired once per hand just before the held item is drawn. This class draws the arm there
 * and lets the game go on to draw the finder itself as usual.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class EchoFinderHand {
    private static final float PI = (float) Math.PI;

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        AvatarRenderState avatar = event.getPlayerState().avatarRenderState;
        if (player == null || avatar == null || player.isInvisible() || !event.getItemStack().is(ModItems.ECHO_FINDER.get())) {
            return;
        }
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        // Everything below is written for the right arm; the left arm is its mirror image.
        float side = right ? 1.0F : -1.0F;
        float swing = event.getSwingProgress();
        float swingRoot = Mth.sqrt(swing);

        PoseStack pose = event.getPoseStack();
        pose.pushPose();

        // 1. The same moves the game is about to apply to the held item (raise when equipped, swing on left click),
        //    copied from FirstPersonHandsAndItemsRenderer. Starting from them keeps the arm glued to the finder
        //    while it moves.
        pose.translate(
                side * -0.4F * Mth.sin(swingRoot * PI),
                0.2F * Mth.sin(swingRoot * PI * 2.0F),
                -0.2F * Mth.sin(swing * PI));
        pose.translate(side * 0.56F, -0.52F + event.getEquipProgress() * -0.6F, -0.72F);
        pose.rotateDegrees(Axis.YP, side * (45.0F + Mth.sin(swing * swing * PI) * -20.0F));
        pose.rotateDegrees(Axis.ZP, side * Mth.sin(swingRoot * PI) * -20.0F);
        pose.rotateDegrees(Axis.XP, Mth.sin(swingRoot * PI) * -80.0F);
        pose.rotateDegrees(Axis.YP, side * -45.0F);
        // Back to the middle of the view, where the arm's own placement starts from.
        pose.translate(side * -0.56F, 0.52F, 0.72F);

        // 2. Where the game puts the arm for a map held in one hand (renderOneHandedMap and renderPlayerArm in
        //    FirstPersonHandsAndItemsRenderer). The hand ends up right behind the dial.
        pose.translate(side * 0.125F, -0.125F, 0.0F);
        pose.rotateDegrees(Axis.ZP, side * 10.0F);
        pose.translate(side * 0.64F, -0.6F, -0.72F);
        pose.rotateDegrees(Axis.YP, side * 45.0F);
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
}
