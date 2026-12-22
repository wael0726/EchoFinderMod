package com.jolojo500.echofinders.util;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

public class ModTags {
    public static class Blocks {
        public static final TagKey<Block> NEEDS_MALEKIUM_TOOL = createTag("needs_malekium_tool");
        public static final TagKey<Block> INCORRECT_FOR_MALEKIUM_TOOL = createTag("incorrect_for_malekium_tool");
        /** Blocks an Echo Finder ping reveals. Defined in data/jolojo500echofinders/tags/block/echo_finder_targets.json. */
        public static final TagKey<Block> ECHO_FINDER_TARGETS = createTag("echo_finder_targets");
        private static TagKey<Block> createTag(String name) {
            return BlockTags.create(Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, name));
        }
    }

    public static class Items {
        /** Items that repair Malekium tools and armor. Defined in data/jolojo500echofinders/tags/item/malekium_tool_materials.json. */
        public static final TagKey<Item> MALEKIUM_TOOL_MATERIALS = createTag("malekium_tool_materials");
        private static TagKey<Item> createTag(String name) {
            return ItemTags.create(Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, name));
        }
    }
}
