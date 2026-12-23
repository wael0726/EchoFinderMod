package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.event.MalekiumArmorEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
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
 * The game draws a player from a "render state", a list of facts copied from the player before every frame, and
 * hands each part (body, armor, held item...) to a "collector". A camouflaged player only needs a few facts
 * changed. A fading player is drawn a second time through a collector that turns body and armor see-through.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class CamouflageRenderer {
    /** How solid the body of a camouflaged player is drawn, from 0 to 1: the value the game uses for invisible team mates. */
    public static final float BODY_ALPHA = 0.15F;
    /** How much of the fade is undone per tick once the player moves: back to normal in a quarter of a second. */
    private static final float FADE_BACK_PER_TICK = 0.2F;

    private static final Identifier ARMOR_OUTER = Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, "textures/entity/equipment/humanoid/malekium.png");
    private static final Identifier ARMOR_LEGS = Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, "textures/entity/equipment/humanoid_leggings/malekium.png");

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
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (drawingFaded || !(event.getRenderState() instanceof AvatarRenderState state) || minecraft.level == null
                || !(minecraft.level.getEntity(state.id) instanceof Player player)) {
            return;
        }
        Fade fade = FADES.get(player);
        float amount = fade == null ? 0.0F : Mth.lerp(state.partialTick, fade.previousAmount, fade.amount);
        if (amount <= 0.0F) {
            return;
        }
        if (amount >= 0.5F || state.isInvisible) {
            // Held items cannot be drawn see-through here, so they go at the halfway point.
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            state.headItem.clear();
            state.heldOnHead.clear();
            state.wornHeadType = null;
            state.showCape = false;
            state.arrowCount = 0;
            state.stingerCount = 0;
            state.parrotOnLeftShoulder = null;
            state.parrotOnRightShoulder = null;
        }
        state.nameTag = null;
        state.scoreText = null;

        if (state.isInvisible) {
            // Camouflaged. The game has a faint way of drawing an invisible body, for players the viewer is
            // allowed to see (invisible team mates). Saying "the viewer may see this one" is all the body needs.
            state.isInvisibleToPlayer = false;
            state.headEquipment = ItemStack.EMPTY;
            state.chestEquipment = ItemStack.EMPTY;
            state.legsEquipment = ItemStack.EMPTY;
            state.feetEquipment = ItemStack.EMPTY;
            return;
        }

        // Fading: draw it again, through a collector that turns the opacity down.
        event.setCanceled(true);
        LivingEntityRenderer renderer = event.getRenderer();
        Identifier skin = renderer.getTextureLocation(state);
        SubmitNodeCollector faded = (SubmitNodeCollector) faded(SubmitNodeCollector.class, event.getSubmitNodeCollector(),
                renderer.getModel(), skin, amount);
        drawingFaded = true;
        try {
            // The last argument is only used for name tags, and the name tag was taken off above.
            renderer.submit(state, event.getPoseStack(), faded, null);
        } finally {
            drawingFaded = false;
        }
    }

    /**
     * A stand-in for the collector that passes every call on, after changing the opacity of models on the way.
     * It is built with {@link Proxy} so that it keeps working when the game adds methods to the collector.
     */
    private static Object faded(Class<?> type, Object target, Object bodyModel, Identifier skin, float amount) {
        // The body fades to a faint outline, everything else to nothing.
        float bodyAlpha = Mth.lerp(amount, 1.0F, BODY_ALPHA);
        float otherAlpha = 1.0F - amount;
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.isDefault()) {
                // The short forms of a call, which end up in one of the calls handled below.
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            if (method.getName().equals("submitModel") && args.length == 9) {
                // model, state, pose, render type, light, overlay, colour, uv mapping, outline colour
                boolean body = args[0] == bodyModel;
                if (body) {
                    args[3] = RenderTypes.entityTranslucentCull(skin);
                } else {
                    args[3] = seeThrough((RenderType) args[3]);
                }
                int colour = (Integer) args[6];
                int alpha = Math.round((colour >>> 24) * (body ? bodyAlpha : otherAlpha));
                args[6] = (alpha << 24) | (colour & 0xFFFFFF);
            }
            Object result;
            try {
                result = method.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
            // order(n) hands out another collector, which needs the same treatment.
            return method.getName().equals("order") ? faded(OrderedSubmitNodeCollector.class, result, bodyModel, skin, amount) : result;
        };
        return Proxy.newProxyInstance(CamouflageRenderer.class.getClassLoader(), new Class<?>[]{type}, handler);
    }

    /**
     * Armor is normally drawn in a way that cannot be see-through. Same texture, other way.
     * Render types are cached, so the same texture always gives the same object and == is enough to recognise one.
     */
    private static RenderType seeThrough(RenderType type) {
        if (type == RenderTypes.armorCutoutNoCull(ARMOR_OUTER) || type == RenderTypes.armorCutoutNoCullGlint(ARMOR_OUTER)) {
            return RenderTypes.entityTranslucent(ARMOR_OUTER);
        }
        if (type == RenderTypes.armorCutoutNoCull(ARMOR_LEGS) || type == RenderTypes.armorCutoutNoCullGlint(ARMOR_LEGS)) {
            return RenderTypes.entityTranslucent(ARMOR_LEGS);
        }
        return type;
    }
}
