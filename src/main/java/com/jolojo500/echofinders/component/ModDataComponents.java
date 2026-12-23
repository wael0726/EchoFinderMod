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

public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENT_TYPES =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, EchoFindersMod.MODID);

    // Saved with the stack (persistent) and sent to the client (networkSynchronized) so the dial can draw it.
    // ignoreSwapAnimation: a ping changes this component, and the hand should not dip as if a new item was equipped.
    // That only covers a change of value, which is why the finder always carries the component (EchoFinderItem.NO_PING).
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EchoPing>> ECHO_PING =
            DATA_COMPONENT_TYPES.registerComponentType("echo_ping",
                    builder -> builder.persistent(EchoPing.CODEC).networkSynchronized(EchoPing.STREAM_CODEC).ignoreSwapAnimation());

    // The sample item an Echo Calibrator tuned the finder with. Absent on a finder that was never tuned.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Holder<Item>>> ECHO_SAMPLE =
            DATA_COMPONENT_TYPES.registerComponentType("echo_sample",
                    builder -> builder.persistent(BuiltInRegistries.ITEM.holderByNameCodec()).networkSynchronized(ByteBufCodecs.holderRegistry(Registries.ITEM)));
}
