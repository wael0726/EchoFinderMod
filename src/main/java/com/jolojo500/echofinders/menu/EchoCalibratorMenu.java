package com.jolojo500.echofinders.menu;

import com.jolojo500.echofinders.block.entity.EchoCalibratorBlockEntity;
import com.jolojo500.echofinders.item.ModItems;
import com.jolojo500.echofinders.radar.EchoTuning;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Echo Calibrator's menu: the slots of the open screen and the rules for moving items between them.
 * <p>
 * A menu exists twice while the screen is open. The server's copy is connected to the real block entity. The
 * client's copy holds stand-ins that the game keeps filled with what the server sends.
 */
public class EchoCalibratorMenu extends AbstractContainerMenu {
    private static final int SLOTS = EchoCalibratorBlockEntity.SLOTS;
    private final Container calibrator;
    private final ContainerData data;

    /** Client side. */
    public EchoCalibratorMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(SLOTS), new SimpleContainerData(2));
    }

    /** Server side, from EchoCalibratorBlockEntity#createMenu. */
    public EchoCalibratorMenu(int containerId, Inventory playerInventory, Container calibrator, ContainerData data) {
        super(ModMenuTypes.ECHO_CALIBRATOR.get(), containerId);
        checkContainerSize(calibrator, SLOTS);
        checkContainerDataCount(data, 2);
        this.calibrator = calibrator;
        this.data = data;
        calibrator.startOpen(playerInventory.player);

        // The positions match the slots drawn in textures/gui/echo_calibrator.png. The calibrator's slots must be
        // added first and in this order, so that slot 0, 1, 2 of the menu are slot 0, 1, 2 of the calibrator.
        addSlot(new CalibratorSlot(calibrator, EchoCalibratorBlockEntity.SLOT_FINDER, 116, 35));
        addSlot(new CalibratorSlot(calibrator, EchoCalibratorBlockEntity.SLOT_SAMPLE, 56, 17));
        addSlot(new CalibratorSlot(calibrator, EchoCalibratorBlockEntity.SLOT_SHARD, 56, 53));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(playerInventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(playerInventory, column, 8 + column * 18, 142));
        }
        addDataSlots(data);
    }

    /** Which items a calibrator slot takes. */
    public static boolean accepts(int slot, ItemStack stack) {
        return switch (slot) {
            case EchoCalibratorBlockEntity.SLOT_FINDER -> stack.is(ModItems.ECHO_FINDER.get());
            case EchoCalibratorBlockEntity.SLOT_SAMPLE -> EchoTuning.forSample(stack.getItem()) != null;
            case EchoCalibratorBlockEntity.SLOT_SHARD -> stack.is(Items.AMETHYST_SHARD);
            default -> false;
        };
    }

    /** How far the tuning is, from 0 to 1. */
    public float progress() {
        int total = data.get(1);
        return total == 0 ? 0.0F : (float) data.get(0) / total;
    }

    /** Shift-click: from the calibrator to the inventory, or from the inventory to the slot that takes the item. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < SLOTS) {
            if (!moveItemStackTo(stack, SLOTS, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            for (int target = 0; target < SLOTS && !moved; target++) {
                moved = accepts(target, stack) && moveItemStackTo(stack, target, target + 1, false);
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return calibrator.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        calibrator.stopOpen(player);
    }

    private static class CalibratorSlot extends Slot {
        CalibratorSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return accepts(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return getContainerSlot() == EchoCalibratorBlockEntity.SLOT_SHARD ? 64 : 1;
        }
    }
}
