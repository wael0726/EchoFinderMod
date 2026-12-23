package com.jolojo500.echofinders.block.custom;

import com.jolojo500.echofinders.block.entity.EchoCalibratorBlockEntity;
import com.jolojo500.echofinders.block.entity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The Echo Calibrator block. The block itself only knows whether it is working ({@link #LIT}, which picks the
 * glowing model and gives off light). Everything it holds and does lives in {@link EchoCalibratorBlockEntity}.
 * <p>
 * When the block is broken the game drops what the block entity holds by itself (any block entity that is a
 * container gets that), so there is nothing to do here for it.
 */
public class EchoCalibratorBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public EchoCalibratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EchoCalibratorBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EchoCalibratorBlockEntity calibrator) {
            player.openMenu(calibrator);
        }
        return InteractionResult.SUCCESS;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // The work is done on the server; the client only shows what the server tells it.
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.ECHO_CALIBRATOR.get(), EchoCalibratorBlockEntity::serverTick);
    }
}
