package com.jolojo500.echofinders.item.custom;

import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.radar.EchoTuning;
import com.jolojo500.echofinders.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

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

    public EchoFinderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            // Malekium ore, or whatever an Echo Calibrator tuned this finder to.
            List<BlockPos> targets = EchoTuning.forFinder(stack).find(serverLevel, player, RANGE, MAX_TARGETS);

            // The component is synced to the client, where the item renderer draws it on the dial.
            stack.set(ModDataComponents.ECHO_PING, new EchoPing(targets, level.getGameTime(), targets.isEmpty() ? EMPTY_PING_LIFETIME : PING_LIFETIME));

            // Two sounds layered: the sculk sensor's click for the ping going out, and an amethyst sound for
            // the answer. A ping that found nothing gets a low click and a low, quiet chime instead.
            boolean found = !targets.isEmpty();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_CLICKING,
                    SoundSource.PLAYERS, 0.8F, found ? 1.1F : 0.7F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    found ? ModSounds.ECHO_FINDER_ANSWER.get() : SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1.0F, found ? 1.0F : 0.6F);
            Component what = EchoTuning.targetName(stack);
            player.displayClientMessage(found
                    ? Component.translatable("message.jolojo500echofinders.echofinder.found", targets.size(), what, RANGE)
                    : Component.translatable("message.jolojo500echofinders.echofinder.none", what, RANGE), true);
            player.getCooldowns().addCooldown(this, COOLDOWN);
        }
        // consume = "the item did something" without the arm swing. The swing tips the dial away from the player,
        // which would hide the start of the echo.
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        // Drop the ping once it has faded so the stack does not carry stale positions around.
        if (!level.isClientSide()) {
            EchoPing ping = stack.get(ModDataComponents.ECHO_PING);
            if (ping != null && ping.isExpired(level.getGameTime())) {
                stack.remove(ModDataComponents.ECHO_PING);
            }
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // A ping changes the stack's components; without this the hand would dip as if a new item was equipped.
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("item.jolojo500echofinders.echofinder.tooltip").withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("item.jolojo500echofinders.echofinder.tooltip.target",
                EchoTuning.targetName(stack).copy().withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("item.jolojo500echofinders.echofinder.tooltip.legend").withStyle(ChatFormatting.DARK_GRAY));
    }
}
