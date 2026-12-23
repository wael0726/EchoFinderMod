package com.jolojo500.echofinders.block.entity;

import com.jolojo500.echofinders.block.custom.EchoCalibratorBlock;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.ModItems;
import com.jolojo500.echofinders.item.custom.EchoFinderItem;
import com.jolojo500.echofinders.menu.EchoCalibratorMenu;
import com.jolojo500.echofinders.radar.EchoTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * What an Echo Calibrator holds and does.
 * <p>
 * It has three slots: a finder, a sample and amethyst shards. While all three are there (and the finder is not
 * already tuned to that sample) it counts up to {@link #TUNE_TICKS}, then writes the sample onto the finder and
 * uses up one shard. The sample is only read, not used up.
 */
public class EchoCalibratorBlockEntity extends BaseContainerBlockEntity {
    public static final int SLOT_FINDER = 0;
    public static final int SLOT_SAMPLE = 1;
    public static final int SLOT_SHARD = 2;
    public static final int SLOTS = 3;
    /** How long tuning takes, in ticks (20 per second). */
    public static final int TUNE_TICKS = 100;

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int progress;
    /** The numbers the open screen needs. The game sends them to the client whenever they change. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? progress : TUNE_TICKS;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                progress = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public EchoCalibratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ECHO_CALIBRATOR.get(), pos, state);
    }

    /** Called by the game every tick, on the server only (see EchoCalibratorBlock#getTicker). */
    public static void serverTick(Level level, BlockPos pos, BlockState state, EchoCalibratorBlockEntity calibrator) {
        boolean working = calibrator.canTune();
        if (working) {
            calibrator.progress++;
            if (calibrator.progress % 20 == 1) {
                level.playSound(null, pos, SoundEvents.SCULK_CLICKING, SoundSource.BLOCKS, 0.5F, 1.0F);
            }
            if (calibrator.progress >= TUNE_TICKS) {
                calibrator.finishTuning();
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2.0F, 1.2F);
                working = false;
            }
            calibrator.setChanged();
        } else if (calibrator.progress != 0) {
            calibrator.progress = 0;
            calibrator.setChanged();
        }
        if (state.getValue(EchoCalibratorBlock.LIT) != working) {
            level.setBlock(pos, state.setValue(EchoCalibratorBlock.LIT, working), Block.UPDATE_ALL);
        }
    }

    private boolean canTune() {
        ItemStack finder = items.get(SLOT_FINDER);
        ItemStack sample = items.get(SLOT_SAMPLE);
        if (!finder.is(ModItems.ECHO_FINDER.get()) || !items.get(SLOT_SHARD).is(Items.AMETHYST_SHARD)
                || sample.isEmpty() || EchoTuning.forSample(sample.getItem()) == null) {
            return false;
        }
        Holder<Item> current = finder.get(ModDataComponents.ECHO_SAMPLE);
        return current == null || current.value() != sample.getItem();
    }

    private void finishTuning() {
        ItemStack finder = items.get(SLOT_FINDER);
        finder.set(ModDataComponents.ECHO_SAMPLE, items.get(SLOT_SAMPLE).getItem().builtInRegistryHolder());
        // An echo of the old target would be misleading on a finder that now looks for something else.
        // Reset and not removed: see EchoFinderItem.NO_PING.
        finder.set(ModDataComponents.ECHO_PING, EchoFinderItem.NO_PING);
        items.get(SLOT_SHARD).shrink(1);
        progress = 0;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        super.setItem(slot, stack);
        if (slot != SLOT_SHARD) {
            // A different finder or sample: start over.
            progress = 0;
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return EchoCalibratorMenu.accepts(slot, stack);
    }

    @Override
    public boolean canTakeItem(Container target, int slot, ItemStack stack) {
        // Hoppers may fill the calibrator but not empty it: a finder would be pulled out before it is tuned.
        return false;
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.jolojo500echofinders.echo_calibrator");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new EchoCalibratorMenu(containerId, inventory, this, data);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        progress = input.getIntOr("Progress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.putInt("Progress", progress);
    }
}
