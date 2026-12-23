package com.jolojo500.echofinders.menu;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, EchoFindersMod.MODID);

    public static final Supplier<MenuType<EchoCalibratorMenu>> ECHO_CALIBRATOR = MENUS.register("echo_calibrator",
            () -> IMenuTypeExtension.create((containerId, inventory, extraData) -> new EchoCalibratorMenu(containerId, inventory)));
}
