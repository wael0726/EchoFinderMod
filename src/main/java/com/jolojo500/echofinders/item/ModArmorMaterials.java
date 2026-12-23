package com.jolojo500.echofinders.item;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.util.ModTags;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

public class ModArmorMaterials {
    /** Points at assets/jolojo500echofinders/equipment/malekium.json, which lists the textures drawn on the player. */
    public static final ResourceKey<EquipmentAsset> MALEKIUM_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID,
            Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, "malekium"));

    // durability multiplier, defense per piece, enchantability, equip sound, toughness, knockback resistance, repair items, textures
    public static final ArmorMaterial MALEKIUM_ARMOR_MATERIAL = new ArmorMaterial(34,
            Map.of(
                    ArmorType.BOOTS, 3,
                    ArmorType.LEGGINGS, 6,
                    ArmorType.CHESTPLATE, 8,
                    ArmorType.HELMET, 3),
            16, SoundEvents.ARMOR_EQUIP_NETHERITE, 2f,
            // No knockback resistance here: every piece gets its own amount in event/MalekiumArmorEvents.
            0f, ModTags.Items.MALEKIUM_TOOL_MATERIALS, MALEKIUM_ASSET);
}
