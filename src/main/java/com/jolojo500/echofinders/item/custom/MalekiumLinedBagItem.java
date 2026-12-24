package com.jolojo500.echofinders.item.custom;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * A bundle with a Malekium lining. It holds what a bundle holds and is used the same way; the one difference is
 * that Echo Finders do not see what is inside (see {@code EchoTuning}).
 */
public class MalekiumLinedBagItem extends BundleItem {
    public MalekiumLinedBagItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("item.jolojo500echofinders.malekium_lined_bag.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
