package com.jolojo500.echofinders.block.entity;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EchoFindersMod.MODID);

    // How to create the block entity, and which blocks may have one.
    public static final Supplier<BlockEntityType<EchoCalibratorBlockEntity>> ECHO_CALIBRATOR = BLOCK_ENTITIES.register("echo_calibrator",
            () -> new BlockEntityType<>(EchoCalibratorBlockEntity::new, ModBlocks.ECHO_CALIBRATOR.get()));
}
