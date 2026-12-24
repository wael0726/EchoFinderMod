package com.jolojo500.echofinders.item;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.custom.EchoFinderItem;
import com.jolojo500.echofinders.item.custom.HammerItem;
import com.jolojo500.echofinders.item.custom.MalekiumLinedBagItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(
            //no need to specify a registry since it extends Deferred register but is for well Items thus making it built for it
            EchoFindersMod.MODID
    );

    public static  void register (IEventBus eventBus){
        ITEMS.register(eventBus);
    }

    public static final DeferredItem<Item> MALEKIUM = ITEMS.registerSimpleItem("malekium");
    public static final DeferredItem<Item> MALEKIUMINGOT = ITEMS.registerSimpleItem("ingot");

    // Since 1.21.5 tools and armor are plain Items: the sword/pickaxe/... behaviour is set through the properties.
    public static final DeferredItem<Item> MALEKIUM_SWORD = ITEMS.registerItem("malekiumsword",
            props -> new Item(props.sword(ModToolTiers.MALEKIUM, 3.5f, -2.4f)));

    public static final DeferredItem<Item> MALEKIUM_PICKAXE = ITEMS.registerItem("malekiumpickaxe",
            props -> new Item(props.pickaxe(ModToolTiers.MALEKIUM, 1.5f, -2.8f)));

    public static final DeferredItem<Item> MALEKIUM_SHOVEL = ITEMS.registerItem("malekiumshovel",
            props -> new Item(props.shovel(ModToolTiers.MALEKIUM, 2f, -3.0f)));

    public static final DeferredItem<Item> MALEKIUM_AXE = ITEMS.registerItem("malekiumaxe",
            props -> new Item(props.axe(ModToolTiers.MALEKIUM, 5, -3f)));

    public static final DeferredItem<Item> MALEKIUM_HOE = ITEMS.registerItem("malekiumhoe",
            props -> new Item(props.hoe(ModToolTiers.MALEKIUM, -3.0f, 0)));

    public static final DeferredItem<Item> MALEKIUM_HELMET = ITEMS.registerItem("malekiumhelmet",
            props -> new Item(props.humanoidArmor(ModArmorMaterials.MALEKIUM_ARMOR_MATERIAL, ArmorType.HELMET)));

    public static final DeferredItem<Item> MALEKIUM_CHESTPLATE = ITEMS.registerItem("malekiumchestplate",
            props -> new Item(props.humanoidArmor(ModArmorMaterials.MALEKIUM_ARMOR_MATERIAL, ArmorType.CHESTPLATE)));

    public static final DeferredItem<Item> MALEKIUM_LEGGINGS = ITEMS.registerItem("malekiumleggings",
            props -> new Item(props.humanoidArmor(ModArmorMaterials.MALEKIUM_ARMOR_MATERIAL, ArmorType.LEGGINGS)));

    public static final DeferredItem<Item> MALEKIUM_BOOTS = ITEMS.registerItem("malekiumboots",
            props -> new Item(props.humanoidArmor(ModArmorMaterials.MALEKIUM_ARMOR_MATERIAL, ArmorType.BOOTS)));

    // tool(material, blocks it mines, attack damage, attack speed, seconds it disables a shield for)
    public static final DeferredItem<HammerItem> MALEKIUM_HAMMER = ITEMS.registerItem("malekiumhammer",
            props -> new HammerItem(props.tool(ModToolTiers.MALEKIUM, BlockTags.MINEABLE_WITH_PICKAXE, 7F, -3.5f, 0F)));

    public static final DeferredItem<EchoFinderItem> ECHO_FINDER = ITEMS.registerItem("echofinder", EchoFinderItem::new,
            props -> props.stacksTo(1).component(ModDataComponents.ECHO_PING.get(), EchoFinderItem.NO_PING));

    // A bundle needs the (empty) contents component from the start, like the vanilla one.
    public static final DeferredItem<MalekiumLinedBagItem> MALEKIUM_LINED_BAG = ITEMS.registerItem("malekium_lined_bag",
            MalekiumLinedBagItem::new,
            props -> props.stacksTo(1).component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY));

}
