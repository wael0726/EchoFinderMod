package com.jolojo500.echofinders.item.custom;

import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.radar.EchoScanner;
import com.jolojo500.echofinders.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

public class EchoFinderItem extends Item {
    /** How far (in blocks) a ping reaches. This distance is the rim of the dial. */
    public static final int RANGE = 40;
    /** Most dots a single ping can put on the dial. */
    public static final int MAX_TARGETS = 32;
    /** How long (in ticks) a ping stays on the dial. */
    public static final int PING_LIFETIME = 200;
    /** How long (in ticks) a ping that found nothing stays: long enough to see the echo leave and the centre dot fade. */
    public static final int EMPTY_PING_LIFETIME = 60;
    /** Ticks before the finder can ping again. */
    public static final int COOLDOWN = 40;
    /**
     * What a finder that has not pinged carries. Every finder has the ping component from the start (see ModItems),
     * because the hand only skips its "new item" dip when a component changes value, not when one appears or
     * disappears. Without this the finder would drop out of view at the start and at the end of every ping.
     */
    public static final EchoPing NO_PING = new EchoPing(List.of(), 0L, 0);

    public EchoFinderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            List<BlockPos> targets = EchoScanner.scan(serverLevel, player.blockPosition(), RANGE, MAX_TARGETS,
                    state -> state.is(ModTags.Blocks.ECHO_FINDER_TARGETS));

            // The component is synced to the client, where the special model renderer draws it on the dial.
            stack.set(ModDataComponents.ECHO_PING, new EchoPing(targets, level.getGameTime(), targets.isEmpty() ? EMPTY_PING_LIFETIME : PING_LIFETIME));

            // Two vanilla sounds layered: the sculk sensor's click for the ping going out and the amethyst
            // chime for the answer. Lower pitched when nothing answered.
            float pitch = targets.isEmpty() ? 0.6F : 1.4F;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_CLICKING,
                    SoundSource.PLAYERS, 0.8F, targets.isEmpty() ? 0.7F : 1.1F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1.0F, pitch);
            player.sendOverlayMessage(targets.isEmpty()
                    ? Component.translatable("message.jolojo500echofinders.echofinder.none", RANGE)
                    : Component.translatable("message.jolojo500echofinders.echofinder.found", targets.size(), RANGE));
            player.getCooldowns().addCooldown(stack, COOLDOWN);
        }
        // CONSUME = "the item did something" without the arm swing. The swing tips the dial away from the player,
        // which would hide the start of the echo.
        return InteractionResult.CONSUME;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        // Clear the ping once it has faded so the stack does not carry stale positions around.
        // It is reset to NO_PING and not removed: see NO_PING.
        EchoPing ping = stack.get(ModDataComponents.ECHO_PING);
        if (ping != null && !ping.equals(NO_PING) && ping.isExpired(level.getGameTime())) {
            stack.set(ModDataComponents.ECHO_PING, NO_PING);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // A ping changes the stack's components; the hand should not dip as if a new item was equipped.
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("item.jolojo500echofinders.echofinder.tooltip").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable("item.jolojo500echofinders.echofinder.tooltip.legend").withStyle(ChatFormatting.DARK_GRAY));
    }
}
