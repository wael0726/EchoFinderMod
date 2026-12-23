package com.jolojo500.echofinders.event;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the Malekium armor does beyond protecting:
 * <ul>
 *   <li>every piece resists knockback (35% for the full set);</li>
 *   <li>the leggings make sneaking faster;</li>
 *   <li>the helmet turns the Darkness effect into a short flicker;</li>
 *   <li>the full set camouflages a player who stands still.</li>
 * </ul>
 * The helmet also hides what its wearer carries from Echo Finders, see {@code EchoTuning}.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class MalekiumArmorEvents {
    /** Knockback resistance per piece, where 1 is all of it. Netherite has 0.1 on every piece. */
    public static final double CHESTPLATE_KNOCKBACK_RESISTANCE = 0.15;
    public static final double LEGGINGS_KNOCKBACK_RESISTANCE = 0.10;
    public static final double HELMET_KNOCKBACK_RESISTANCE = 0.05;
    public static final double BOOTS_KNOCKBACK_RESISTANCE = 0.05;
    /**
     * Added to the sneaking speed, which is a share of the walking speed: 0.3 without help, and 0.15 more for each
     * level of Swift Sneak (0.75 at level III). With 0.35 the leggings land between level II and level III.
     */
    public static final double LEGGINGS_SNEAKING_SPEED = 0.35;
    /**
     * Darkness of level I is cut down to this many ticks for a helmet wearer. The effect needs 22 ticks to reach
     * full strength and starts fading 22 ticks before it ends, so with 30 it gets to about a third and is gone:
     * a flicker. Stronger levels are left alone.
     */
    public static final int HELMET_DARKNESS_TICKS = 30;
    /** Ticks a player in the full set has to stand still to be camouflaged: 5 seconds. */
    public static final int CAMOUFLAGE_DELAY = 100;
    /** The player fades out over this many ticks at the end of the delay: the last 2 seconds. */
    public static final int CAMOUFLAGE_FADE = 40;
    /** A camouflaged player is noticed by mobs from this share of the usual distance. */
    public static final double CAMOUFLAGE_MOB_SIGHT = 0.5;
    /** What the game itself already multiplies the distance by for an invisible entity in full armor. */
    private static final double INVISIBLE_IN_FULL_ARMOR = 0.7;

    /** Server side only. Weak keys: an entry goes away with its player. */
    private static final Map<Player, Stillness> STILLNESS = new WeakHashMap<>();

    private static class Stillness {
        Vec3 lastPosition = Vec3.ZERO;
        int ticks;
        boolean camouflaged;
    }

    @SubscribeEvent
    public static void addArmorBonuses(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.is(ModItems.MALEKIUM_CHESTPLATE.get())) {
            add(event, Attributes.KNOCKBACK_RESISTANCE, "chestplate_knockback_resistance", CHESTPLATE_KNOCKBACK_RESISTANCE, EquipmentSlotGroup.CHEST);
        } else if (stack.is(ModItems.MALEKIUM_LEGGINGS.get())) {
            add(event, Attributes.KNOCKBACK_RESISTANCE, "leggings_knockback_resistance", LEGGINGS_KNOCKBACK_RESISTANCE, EquipmentSlotGroup.LEGS);
            add(event, Attributes.SNEAKING_SPEED, "leggings_sneaking_speed", LEGGINGS_SNEAKING_SPEED, EquipmentSlotGroup.LEGS);
        } else if (stack.is(ModItems.MALEKIUM_HELMET.get())) {
            add(event, Attributes.KNOCKBACK_RESISTANCE, "helmet_knockback_resistance", HELMET_KNOCKBACK_RESISTANCE, EquipmentSlotGroup.HEAD);
        } else if (stack.is(ModItems.MALEKIUM_BOOTS.get())) {
            add(event, Attributes.KNOCKBACK_RESISTANCE, "boots_knockback_resistance", BOOTS_KNOCKBACK_RESISTANCE, EquipmentSlotGroup.FEET);
        }
    }

    private static void add(ItemAttributeModifierEvent event, Holder<Attribute> attribute, String name, double amount, EquipmentSlotGroup slot) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EchoFindersMod.MODID, "malekium_" + name);
        event.addModifier(attribute, new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE), slot);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        shortenDarkness(player);
        updateCamouflage(player);
    }

    /** A Warden gives everyone near it Darkness again every six seconds, so the wearer sees one flicker each time. */
    private static void shortenDarkness(Player player) {
        MobEffectInstance darkness = player.getEffect(MobEffects.DARKNESS);
        if (darkness != null && darkness.getAmplifier() == 0 && !darkness.isInfiniteDuration()
                && darkness.getDuration() > HELMET_DARKNESS_TICKS && wears(player, EquipmentSlot.HEAD, ModItems.MALEKIUM_HELMET.get())) {
            player.removeEffect(MobEffects.DARKNESS);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, HELMET_DARKNESS_TICKS, 0,
                    darkness.isAmbient(), darkness.isVisible(), darkness.showIcon()));
        }
    }

    /**
     * Camouflage uses the game's own "invisible" flag. The game sends that flag to every client, mobs already
     * see an invisible player less well, and the name tag and shadow go away with it. The client draws the
     * fade and then a faint outline instead of nothing, see {@code client.CamouflageRenderer}.
     */
    private static void updateCamouflage(Player player) {
        Stillness stillness = STILLNESS.computeIfAbsent(player, key -> new Stillness());
        Vec3 position = player.position();
        // Looking around is fine. Moving, swinging an arm or getting hurt is not.
        boolean still = position.equals(stillness.lastPosition) && !player.swinging && player.hurtTime == 0
                && player.isAlive() && !player.isSpectator() && wearsFullSet(player);
        stillness.lastPosition = position;
        stillness.ticks = still ? stillness.ticks + 1 : 0;

        boolean camouflaged = stillness.ticks >= CAMOUFLAGE_DELAY;
        if (camouflaged) {
            // Every tick: the game clears the flag whenever the player's potion effects change.
            player.setInvisible(true);
            if (!stillness.camouflaged) {
                player.displayClientMessage(Component.translatable("message.jolojo500echofinders.camouflage"), true);
            }
        } else if (stillness.camouflaged) {
            player.setInvisible(player.hasEffect(MobEffects.INVISIBILITY));
        }
        stillness.camouflaged = camouflaged;
    }

    @SubscribeEvent
    public static void onMobLooksAtPlayer(LivingEvent.LivingVisibilityEvent event) {
        if (event.getEntity() instanceof Player player && isCamouflaged(player)) {
            event.modifyVisibility(CAMOUFLAGE_MOB_SIGHT / INVISIBLE_IN_FULL_ARMOR);
        }
    }

    /**
     * How far the fade is after standing still for that many ticks: 0 is fully visible, 1 is camouflaged.
     * The client counts the ticks itself for every player it sees, so the fade needs no extra network traffic.
     */
    public static float camouflageProgress(int stillTicks) {
        return Math.clamp((stillTicks - (CAMOUFLAGE_DELAY - CAMOUFLAGE_FADE)) / (float) CAMOUFLAGE_FADE, 0.0F, 1.0F);
    }

    /** Server side: whether this player is camouflaged right now. */
    public static boolean isCamouflaged(Player player) {
        Stillness stillness = STILLNESS.get(player);
        return stillness != null && stillness.camouflaged;
    }

    /**
     * Client side: whether this player stands the way camouflage needs. It goes by what the server sends to every
     * client anyway: the armor, the position, the arm swing and the hurt flash.
     */
    public static boolean standsStillInFullSet(Player player) {
        return wearsFullSet(player) && !player.swinging && player.hurtTime == 0
                && player.getX() == player.xo && player.getY() == player.yo && player.getZ() == player.zo;
    }

    public static boolean wearsFullSet(Player player) {
        return wears(player, EquipmentSlot.HEAD, ModItems.MALEKIUM_HELMET.get())
                && wears(player, EquipmentSlot.CHEST, ModItems.MALEKIUM_CHESTPLATE.get())
                && wears(player, EquipmentSlot.LEGS, ModItems.MALEKIUM_LEGGINGS.get())
                && wears(player, EquipmentSlot.FEET, ModItems.MALEKIUM_BOOTS.get());
    }

    private static boolean wears(Player player, EquipmentSlot slot, Item item) {
        return player.getItemBySlot(slot).is(item);
    }
}
