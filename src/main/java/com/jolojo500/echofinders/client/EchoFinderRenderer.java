package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.custom.EchoFinderItem;
import com.jolojo500.echofinders.radar.RadarDial;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws the Echo Finder: the normal flat item first, then the radar dots on top of its face.
 * <p>
 * How the pieces fit together (all three are needed, miss one and nothing shows up):
 * <ol>
 *   <li>{@code models/item/echofinder.json} has the parent {@code builtin/entity}. That is what tells the game
 *       "do not draw this item yourself, ask its custom renderer".</li>
 *   <li>{@link ClientEvents#registerClientExtensions} tells NeoForge that this class is that custom renderer.</li>
 *   <li>Because the item's own model is now empty, the texture lives in a second model,
 *       {@code models/item/echofinder_base.json}, which {@link ClientEvents#registerAdditionalModels} loads
 *       and which is drawn by hand below.</li>
 * </ol>
 */
public class EchoFinderRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ModelResourceLocation BASE_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(EchoFindersMod.MODID, "item/echofinder_base"));

    /** One texture pixel, in model units (the item is 1 unit wide and 16 pixels wide). */
    private static final float PIXEL = 1.0F / 16.0F;
    /** A flat item is one pixel thick, centred on z = 0.5, so its front face sits at 8.5 pixels. The dots float just above it. */
    private static final float FACE_Z = 8.5F * PIXEL + 0.002F;

    public EchoFinderRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();

        // 1. The item itself. When this method is called the game has already applied the hand/GUI transform and
        //    moved the origin to the item's corner (so the item spans 0..1). ItemRenderer#render does that corner
        //    shift again, so it is undone first. ItemDisplayContext.NONE = "no extra transform".
        BakedModel base = minecraft.getModelManager().getModel(BASE_MODEL);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        minecraft.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, poseStack, bufferSource, packedLight, packedOverlay, base);
        poseStack.popPose();

        // 2. The dots.
        EchoPing ping = stack.get(ModDataComponents.ECHO_PING);
        Player player = minecraft.player;
        if (ping == null) {
            return;
        }
        boolean fake = player == null || minecraft.level == null;
        float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        Vec3 position = fake ? Vec3.ZERO : player.getPosition(partialTick);
        float age = fake ? 100.0F : ping.age(minecraft.level.getGameTime(), partialTick);

        // debugQuads = plain coloured quads: needs only a position and a colour per corner, blends with alpha,
        // is visible from both sides and ignores lighting, so the dots glow in the dark.
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.debugQuads());
        Matrix4f pose = poseStack.last().pose();
        for (RadarDial.Dot dot : RadarDial.layout(ping, position.x, position.y, position.z, fake ? 0.0F : player.getViewYRot(partialTick), age, EchoFinderItem.RANGE)) {
            float half = dot.size() / 2.0F;
            // Texture pixels -> model units. Texture y grows downwards, model y grows upwards.
            float left = (dot.x() - half) * PIXEL;
            float right = (dot.x() + half) * PIXEL;
            float top = 1.0F - (dot.y() - half) * PIXEL;
            float bottom = 1.0F - (dot.y() + half) * PIXEL;
            buffer.addVertex(pose, left, bottom, FACE_Z).setColor(dot.argb());
            buffer.addVertex(pose, right, bottom, FACE_Z).setColor(dot.argb());
            buffer.addVertex(pose, right, top, FACE_Z).setColor(dot.argb());
            buffer.addVertex(pose, left, top, FACE_Z).setColor(dot.argb());
        }
    }
}
