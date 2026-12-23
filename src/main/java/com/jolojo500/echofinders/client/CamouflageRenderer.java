package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.event.MalekiumArmorEvents;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the camouflage of the Malekium set: a player who stands still fades out, and what is left is a faint
 * outline of their body.
 * <p>
 * The fade is counted here, on the client, for every player in view: the armor, the position and the arm swing
 * of other players are known to the client anyway. Once the server agrees that the player is camouflaged it marks
 * them invisible, which also removes the name tag and the shadow.
 * <p>
 * To draw a fading player, the normal drawing is cancelled and run again with everything turned see-through.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class CamouflageRenderer {
    /** How solid the body of a camouflaged player is drawn, from 0 to 1. The game uses the same value for invisible team mates. */
    public static final float BODY_ALPHA = 0.15F;
    /** How much of the fade is undone per tick once the player moves: back to normal in a quarter of a second. */
    private static final float FADE_BACK_PER_TICK = 0.2F;

    private static final ResourceLocation ARMOR_OUTER = ResourceLocation.fromNamespaceAndPath(EchoFindersMod.MODID, "textures/models/armor/malekium_layer_1.png");
    private static final ResourceLocation ARMOR_LEGS = ResourceLocation.fromNamespaceAndPath(EchoFindersMod.MODID, "textures/models/armor/malekium_layer_2.png");

    /** Weak keys: an entry goes away with its player. */
    private static final Map<Player, Fade> FADES = new WeakHashMap<>();
    /** True while this class is running the player's renderer itself, so that second run is left alone. */
    private static boolean drawingFaded;

    private static class Fade {
        int stillTicks;
        /** 0 is fully visible, 1 is camouflaged. */
        float amount;
        float previousAmount;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (AbstractClientPlayer player : level.players()) {
            Fade fade = FADES.computeIfAbsent(player, key -> new Fade());
            boolean still = MalekiumArmorEvents.standsStillInFullSet(player);
            fade.stillTicks = still ? fade.stillTicks + 1 : 0;
            fade.previousAmount = fade.amount;
            if (still && player.isInvisible()) {
                // The server says so already, for example for a player who was camouflaged before coming into view.
                fade.amount = 1.0F;
            } else {
                float wanted = MalekiumArmorEvents.camouflageProgress(fade.stillTicks);
                fade.amount = wanted < fade.amount ? Math.max(wanted, fade.amount - FADE_BACK_PER_TICK) : wanted;
            }
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (drawingFaded || !(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        Fade fade = FADES.get(player);
        float amount = fade == null ? 0.0F : Mth.lerp(event.getPartialTick(), fade.previousAmount, fade.amount);
        if (amount <= 0.0F) {
            return;
        }
        event.setCanceled(true);

        PlayerRenderer renderer = event.getRenderer();
        MultiBufferSource faded = fadedBuffers(event.getMultiBufferSource(), renderer, player, amount);
        // An invisible player's body is skipped altogether, so the flag is off for the length of this one call.
        // This is the client's copy of the player: the server's flag is not touched.
        boolean invisible = player.isInvisible();
        drawingFaded = true;
        if (invisible) {
            player.setInvisible(false);
        }
        try {
            renderer.render(player, Mth.lerp(event.getPartialTick(), player.yRotO, player.getYRot()), event.getPartialTick(),
                    event.getPoseStack(), faded, event.getPackedLight());
        } finally {
            if (invisible) {
                player.setInvisible(true);
            }
            drawingFaded = false;
        }
    }

    /**
     * Wraps the place the renderer draws into. The renderer asks for a "render type" for every part it draws
     * (body, armor, held item, name tag...), and the wrapper answers with a see-through version.
     * <p>
     * Render types are cached, so the same texture always gives the same object and == is enough to recognise one.
     */
    private static MultiBufferSource fadedBuffers(MultiBufferSource buffers, PlayerRenderer renderer, AbstractClientPlayer player, float amount) {
        ResourceLocation skin = renderer.getTextureLocation(player);
        RenderType body = renderer.getModel().renderType(skin);
        RenderType armorOuter = RenderType.armorCutoutNoCull(ARMOR_OUTER);
        RenderType armorLegs = RenderType.armorCutoutNoCull(ARMOR_LEGS);
        // The body fades to a faint outline, everything else to nothing.
        float bodyAlpha = Mth.lerp(amount, 1.0F, BODY_ALPHA);
        float otherAlpha = 1.0F - amount;
        return type -> {
            if (type == body) {
                return new Faded(buffers.getBuffer(RenderType.itemEntityTranslucentCull(skin)), bodyAlpha);
            }
            if (otherAlpha <= 0.0F || type == RenderType.armorEntityGlint()) {
                return NOWHERE;
            }
            // Armor and blocks are normally drawn in a way that cannot be see-through. Same textures, other way.
            if (type == armorOuter) {
                return new Faded(buffers.getBuffer(RenderType.entityTranslucent(ARMOR_OUTER)), otherAlpha);
            }
            if (type == armorLegs) {
                return new Faded(buffers.getBuffer(RenderType.entityTranslucent(ARMOR_LEGS)), otherAlpha);
            }
            if (type == Sheets.cutoutBlockSheet()) {
                return new Faded(buffers.getBuffer(Sheets.translucentItemSheet()), otherAlpha);
            }
            // Items and name tags can be see-through as they are. The few things that cannot (a cape, a shield)
            // stay solid until the fade is over.
            return new Faded(buffers.getBuffer(type), otherAlpha);
        };
    }

    /** Passes everything on, with the opacity turned down. */
    private record Faded(VertexConsumer target, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            target.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            target.setColor(red, green, blue, Math.round(alpha * this.alpha));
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
