package com.jolojo500.echofinders.block.custom;

import com.jolojo500.echofinders.block.entity.EchoCalibratorBlockEntity;
import com.jolojo500.echofinders.block.entity.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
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
 */
public class EchoCalibratorBlock extends BaseEntityBlock {
    public static final MapCodec<EchoCalibratorBlock> CODEC = simpleCodec(EchoCalibratorBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public EchoCalibratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // Blocks with a block entity are invisible by default (they are expected to draw themselves).
        return RenderShape.MODEL;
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
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // Also called when only LIT changes; this drops the contents only when the block is really gone.
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // The work is done on the server; the client only shows what the server tells it.
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.ECHO_CALIBRATOR.get(), EchoCalibratorBlockEntity::serverTick);
    }
}
