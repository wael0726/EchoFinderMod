package com.jolojo500.echofinders.component;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.UnaryOperator;

public class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES =
            DeferredRegister.createDataComponents(EchoFindersMod.MODID);

    private static <T>DeferredHolder<DataComponentType<?>, DataComponentType<T>> register(String name,
                                                                                          UnaryOperator<DataComponentType.Builder<T>> builderOperator){
        return DATA_COMPONENT_TYPES.register(name, ()->builderOperator.apply(DataComponentType.builder()).build());
    }

    // Saved with the stack (persistent) and sent to the client (networkSynchronized) so the dial can draw it.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EchoPing>> ECHO_PING = register("echo_ping",
            builder -> builder.persistent(EchoPing.CODEC).networkSynchronized(EchoPing.STREAM_CODEC));

    // The sample item an Echo Calibrator tuned the finder with. Absent on a finder that was never tuned.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Holder<Item>>> ECHO_SAMPLE = register("echo_sample",
            builder -> builder.persistent(BuiltInRegistries.ITEM.holderByNameCodec()).networkSynchronized(ByteBufCodecs.holderRegistry(Registries.ITEM)));
}
