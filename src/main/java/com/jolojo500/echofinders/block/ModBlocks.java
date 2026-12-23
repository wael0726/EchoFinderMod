package com.jolojo500.echofinders.block;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.block.custom.EchoCalibratorBlock;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Function;
import java.util.function.UnaryOperator;

public class ModBlocks {
    public static DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(EchoFindersMod.MODID);

    public static final DeferredBlock<Block> MALEKIUM_ORE_BLOCK = registerBlock("oreblock",
            props -> new DropExperienceBlock(UniformInt.of(2,4), props),
            props -> props.strength(3f).requiresCorrectToolForDrops().sound(SoundType.STONE));

    public static final DeferredBlock<Block> MALEKIUM_DEEPSLATE_BLOCK = registerBlock("deepslatemalekium",
            props -> new DropExperienceBlock(UniformInt.of(3,6), props),
            props -> props.strength(4f).requiresCorrectToolForDrops().sound(SoundType.STONE));

    public static final DeferredBlock<Block> MALEKIUM_BLOCK = registerBlock("malekiumblock",
            Block::new,
            props -> props.strength(4f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST));

    public static final DeferredBlock<Block> ECHO_CALIBRATOR = registerBlock("echo_calibrator",
            EchoCalibratorBlock::new,
            props -> props.strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.SCULK_CATALYST)
                    // Glows while it is tuning a finder.
                    .lightLevel(state -> state.getValue(EchoCalibratorBlock.LIT) ? 7 : 0));


    // The block (and its item) must know its own id when it is created, so the properties are handed in by the register.
    private static DeferredBlock<Block> registerBlock(String name, Function<BlockBehaviour.Properties, Block> factory,
                                                      UnaryOperator<BlockBehaviour.Properties> properties) {
        DeferredBlock<Block> toReturn = BLOCKS.registerBlock(name, factory, properties);
        ModItems.ITEMS.registerSimpleBlockItem(name, toReturn);
        return toReturn;
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
