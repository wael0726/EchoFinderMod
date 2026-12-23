package com.jolojo500.echofinders.radar;

import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.ModItems;
import com.jolojo500.echofinders.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What an Echo Finder looks for.
 * <p>
 * A new finder looks for Malekium ore. The Echo Calibrator can tune it to something else by reading a sample
 * item, and the finder then remembers that sample (the {@code echo_sample} data component). This class turns a
 * sample into a {@link Target}:
 * <ul>
 *   <li>a piece of armor (helmet, chestplate, leggings, boots): players wearing that piece;</li>
 *   <li>an ore block (diamond ore, deepslate diamond ore...): every block in the same {@code c:ores/...} tag,
 *       so the stone and deepslate versions count as one;</li>
 *   <li>an item named after an ore (diamond, raw iron, iron ingot, coal, redstone...): the blocks of the tag
 *       {@code c:ores/<name>}.</li>
 * </ul>
 * A finder tuned to an ore also shows players who carry it: the sample item, the ore block, or the raw, ingot,
 * gem, dust or nugget form of the same material. Bundles and shulker boxes in the inventory are searched too.
 * A player wearing a Malekium helmet hides everything they carry. Armor that is worn is never hidden, and the
 * Malekium helmet itself cannot be a sample.
 * <p>
 * The {@code c:} tags are the ones mods share for common materials, so ores from other mods work as long as they
 * are tagged the usual way.
 */
public final class EchoTuning {
    /** Item tags that name a material: an item in {@code c:gems/diamond} is made of "diamond". */
    private static final List<String> MATERIAL_TAGS = List.of("gems/", "raw_materials/", "ingots/", "dusts/", "nuggets/");
    private static final TagKey<Block> ALL_ORES = oreTag("");
    private static final List<TagKey<Item>> ARMOR_PIECES = List.of(ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR);
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** How deep to look into bundles and shulker boxes: a bundle inside a shulker box is still searched. */
    private static final int BAG_DEPTH = 2;

    /** The target of a finder that was never tuned. */
    public static final Target MALEKIUM = oreTarget(state -> state.is(ModTags.Blocks.ECHO_FINDER_TARGETS), Set.of("malekium"), null);

    private EchoTuning() {
    }

    /**
     * Either {@code worn} is set, or {@code blocks} and {@code carried} are.
     *
     * @param blocks  the blocks to look for, or null
     * @param carried the items that give away a player who carries them, or null
     * @param worn    the piece of armor whose wearers to look for, or null
     */
    public record Target(@Nullable Predicate<BlockState> blocks, @Nullable Predicate<ItemStack> carried, @Nullable Item worn) {
        /** Runs the search around {@code pinger}. Returns up to {@code maxResults} positions, nearest first. */
        public List<BlockPos> find(ServerLevel level, Player pinger, int range, int maxResults) {
            BlockPos origin = pinger.blockPosition();
            List<BlockPos> found = new ArrayList<>();
            if (blocks != null) {
                found.addAll(EchoScanner.scan(level, origin, range, maxResults, blocks));
            }
            for (Player other : level.players()) {
                if (other != pinger && !other.isSpectator() && other.blockPosition().distSqr(origin) <= (double) range * range
                        && shows(other)) {
                    found.add(other.blockPosition());
                }
            }
            found.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
            return found.size() > maxResults ? List.copyOf(found.subList(0, maxResults)) : found;
        }

        /** Whether a finder with this target shows that player. */
        public boolean shows(Player player) {
            if (worn != null) {
                for (EquipmentSlot slot : ARMOR_SLOTS) {
                    if (player.getItemBySlot(slot).is(worn)) {
                        return true;
                    }
                }
                return false;
            }
            if (carried == null || hidesWhatTheyCarry(player)) {
                return false;
            }
            Inventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (holds(inventory.getItem(slot), carried, BAG_DEPTH)) {
                    return true;
                }
            }
            return false;
        }
    }

    /** The Malekium helmet keeps finders from seeing what its wearer carries. */
    public static boolean hidesWhatTheyCarry(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MALEKIUM_HELMET.get());
    }

    /** What this finder looks for: its sample's target, or Malekium ore if it was never tuned. */
    public static Target forFinder(ItemStack finder) {
        Holder<Item> sample = finder.get(ModDataComponents.ECHO_SAMPLE);
        Target target = sample == null ? null : forSample(sample.value());
        return target == null ? MALEKIUM : target;
    }

    /** The name shown to the player for what this finder looks for. */
    public static Component targetName(ItemStack finder) {
        Holder<Item> sample = finder.get(ModDataComponents.ECHO_SAMPLE);
        if (sample == null || forSample(sample.value()) == null) {
            return Component.translatable("item.jolojo500echofinders.echofinder.target.malekium");
        }
        return new ItemStack(sample).getHoverName();
    }

    /** The target a sample stands for, or null if the calibrator cannot use this item. */
    @Nullable
    public static Target forSample(Item sample) {
        Holder<Item> item = sample.builtInRegistryHolder();
        for (TagKey<Item> piece : ARMOR_PIECES) {
            if (item.is(piece)) {
                // The Malekium helmet is the one piece that cannot be tracked.
                return sample == ModItems.MALEKIUM_HELMET.get() ? null : new Target(null, null, sample);
            }
        }

        Set<TagKey<Block>> oreTags = new LinkedHashSet<>();
        Set<String> materials = new LinkedHashSet<>();
        if (sample instanceof BlockItem blockItem) {
            Block block = blockItem.getBlock();
            Holder<Block> holder = block.builtInRegistryHolder();
            holder.tags().filter(tag -> isOreTag(tag.location())).forEach(tag -> {
                oreTags.add(tag);
                materials.add(tag.location().getPath().substring("ores/".length()));
            });
            if (oreTags.isEmpty() && (holder.is(ALL_ORES) || holder.is(ModTags.Blocks.ECHO_FINDER_TARGETS))) {
                // An ore without a tag of its own: look for exactly that block.
                return oreTarget(state -> state.is(block), Set.of(), sample);
            }
        }
        if (oreTags.isEmpty()) {
            // Not an ore block: go by the item's name. (Redstone dust is a "block item" too, it places the wire.)
            Set<String> names = new LinkedHashSet<>();
            item.tags().forEach(tag -> {
                for (String prefix : MATERIAL_TAGS) {
                    if (tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith(prefix)) {
                        names.add(tag.location().getPath().substring(prefix.length()));
                    }
                }
            });
            // Items without a material tag: coal is "coal", raw iron is "raw_iron" -> "iron".
            String path = BuiltInRegistries.ITEM.getKey(sample).getPath();
            names.add(path.startsWith("raw_") ? path.substring(4) : path);
            for (String name : names) {
                TagKey<Block> tag = oreTag("/" + name);
                if (BuiltInRegistries.BLOCK.getTagOrEmpty(tag).iterator().hasNext()) {
                    oreTags.add(tag);
                    materials.add(name);
                }
            }
        }
        if (oreTags.isEmpty()) {
            return null;
        }
        List<TagKey<Block>> tags = List.copyOf(oreTags);
        return oreTarget(state -> {
            for (TagKey<Block> tag : tags) {
                if (state.is(tag)) {
                    return true;
                }
            }
            return false;
        }, materials, sample);
    }

    /**
     * A target for ore blocks, and for the players who carry that ore.
     *
     * @param materials material names such as "diamond": an item in {@code c:gems/diamond} gives its carrier away
     * @param sample    the sample item, which always gives its carrier away; null for an untuned finder
     */
    private static Target oreTarget(Predicate<BlockState> blocks, Set<String> materials, @Nullable Item sample) {
        List<TagKey<Item>> itemTags = new ArrayList<>();
        for (String material : materials) {
            for (String prefix : MATERIAL_TAGS) {
                itemTags.add(ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", prefix + material)));
            }
        }
        return new Target(blocks, stack -> {
            if (sample != null && stack.is(sample)) {
                return true;
            }
            if (stack.getItem() instanceof BlockItem blockItem && blocks.test(blockItem.getBlock().defaultBlockState())) {
                return true;
            }
            for (TagKey<Item> tag : itemTags) {
                if (stack.is(tag)) {
                    return true;
                }
            }
            return false;
        }, null);
    }

    /** Whether the stack is wanted, or is a bundle or shulker box with something wanted inside. */
    private static boolean holds(ItemStack stack, Predicate<ItemStack> wanted, int bagDepth) {
        if (stack.isEmpty()) {
            return false;
        }
        if (wanted.test(stack)) {
            return true;
        }
        if (bagDepth == 0) {
            return false;
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            for (ItemStack inside : bundle.items()) {
                if (holds(inside, wanted, bagDepth - 1)) {
                    return true;
                }
            }
        }
        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            for (ItemStack inside : container.nonEmptyItems()) {
                if (holds(inside, wanted, bagDepth - 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** {@code c:ores/diamond} is an ore tag; {@code c:ores} itself and {@code c:ores_in_ground/stone} are not. */
    private static boolean isOreTag(ResourceLocation tag) {
        return tag.getNamespace().equals("c") && tag.getPath().startsWith("ores/");
    }

    private static TagKey<Block> oreTag(String suffix) {
        return BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "ores" + suffix));
    }
}
