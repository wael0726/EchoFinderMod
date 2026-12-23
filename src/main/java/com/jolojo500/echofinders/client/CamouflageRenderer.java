package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.event.MalekiumArmorEvents;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Draws a camouflaged player (full Malekium set, standing still) as a faint outline of their body.
 * <p>
 * The server marks such a player invisible, and the game would then draw no body but still draw the armor and
 * whatever is held. Here the normal drawing is cancelled and run again with two changes: the body goes out
 * almost see-through, and everything else (armor, held items, cape, name tag) goes nowhere.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class CamouflageRenderer {
    /** How solid the body is drawn, from 0 to 1. The game uses the same value for invisible team mates. */
    public static final float BODY_ALPHA = 0.15F;
    /** True while this class is running the player's renderer itself, so that second run is left alone. */
    private static boolean drawingOutline;

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (drawingOutline || !(event.getEntity() instanceof AbstractClientPlayer player)
                || !MalekiumArmorEvents.looksCamouflaged(player)) {
            return;
        }
        event.setCanceled(true);

        PlayerRenderer renderer = event.getRenderer();
        ResourceLocation skin = renderer.getTextureLocation(player);
        // The renderer asks for this exact render type when it draws the body. Render types are cached, so the
        // same texture always gives the same object and == is enough to recognise it.
        RenderType body = renderer.getModel().renderType(skin);
        RenderType seeThrough = RenderType.itemEntityTranslucentCull(skin);
        MultiBufferSource buffers = event.getMultiBufferSource();
        MultiBufferSource bodyOnly = type -> type == body ? new Faded(buffers.getBuffer(seeThrough)) : NOWHERE;

        drawingOutline = true;
        // An invisible player's body is skipped altogether, so the flag is off for the length of this one call.
        // This is the client's copy of the player: the server's flag is not touched.
        player.setInvisible(false);
        try {
            renderer.render(player, Mth.lerp(event.getPartialTick(), player.yRotO, player.getYRot()), event.getPartialTick(),
                    event.getPoseStack(), bodyOnly, event.getPackedLight());
        } finally {
            player.setInvisible(true);
            drawingOutline = false;
        }
    }

    /** Passes everything on, with the opacity turned down. */
    private record Faded(VertexConsumer target) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            target.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            target.setColor(red, green, blue, Math.round(alpha * BODY_ALPHA));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            target.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            target.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            target.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            target.setNormal(x, y, z);
            return this;
        }
    }

    /** Takes what is drawn into it and drops it. */
    private static final VertexConsumer NOWHERE = new VertexConsumer() {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    };
}
