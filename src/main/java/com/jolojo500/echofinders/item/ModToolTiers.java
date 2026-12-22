package com.jolojo500.echofinders.item;

import com.jolojo500.echofinders.util.ModTags;
import net.minecraft.world.item.ToolMaterial;

public class ModToolTiers {
    // incorrect-blocks tag, durability, mining speed, attack damage bonus, enchantability, repair items
    public static final ToolMaterial MALEKIUM = new ToolMaterial(ModTags.Blocks.INCORRECT_FOR_MALEKIUM_TOOL,
            1400, 4f, 3f, 28, ModTags.Items.MALEKIUM_TOOL_MATERIALS);
}
