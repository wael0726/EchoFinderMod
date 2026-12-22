package com.jolojo500.echofinders.component;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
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
}
