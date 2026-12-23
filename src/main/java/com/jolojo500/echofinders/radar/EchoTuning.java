package com.jolojo500.echofinders.radar;

import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.ModItems;
import com.jolojo500.echofinders.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 *   <li>a helmet: players wearing that helmet;</li>
 *   <li>an ore block (diamond ore, deepslate diamond ore...): every block in the same {@code c:ores/...} tag,
 *       so the stone and deepslate versions count as one;</li>
 *   <li>an item named after an ore (diamond, raw iron, iron ingot, coal, redstone...): the blocks of the tag
 *       {@code c:ores/<name>}.</li>
 * </ul>
 * The {@code c:} tags are the ones mods share for common materials, so ores from other mods work as long as they
 * are tagged the usual way.
 */
public final class EchoTuning {
    /** Item tags that name a material: an item in {@code c:gems/diamond} is made of "diamond". */
    private static final List<String> MATERIAL_TAGS = List.of("gems/", "raw_materials/", "ingots/", "dusts/", "nuggets/");
    private static final TagKey<Block> ALL_ORES = oreTag("");

    /** The target of a finder that was never tuned. */
    public static final Target MALEKIUM = new Target(state -> state.is(ModTags.Blocks.ECHO_FINDER_TARGETS), null);

    private EchoTuning() {
    }

    /**
     * Exactly one of the two is set.
     *
     * @param blocks the blocks to look for, or null
     * @param helmet the helmet whose wearers to look for, or null
     */
    public record Target(@Nullable Predicate<BlockState> blocks, @Nullable Item helmet) {
        /** Runs the search around {@code pinger}. Returns up to {@code maxResults} positions, nearest first. */
        public List<BlockPos> find(ServerLevel level, Player pinger, int range, int maxResults) {
            BlockPos origin = pinger.blockPosition();
            if (blocks != null) {
                return EchoScanner.scan(level, origin, range, maxResults, blocks);
            }
            List<BlockPos> found = new ArrayList<>();
            for (Player other : level.players()) {
                if (other != pinger && !other.isSpectator() && other.getItemBySlot(EquipmentSlot.HEAD).is(helmet)
                        && other.blockPosition().distSqr(origin) <= (double) range * range) {
                    found.add(other.blockPosition());
                }
            }
            found.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
            return found.size() > maxResults ? List.copyOf(found.subList(0, maxResults)) : found;
        }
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
        if (item.is(ItemTags.HEAD_ARMOR)) {
            // A Malekium helmet hides its wearer from finders, so there is nothing to tune to.
            return sample == ModItems.MALEKIUM_HELMET.get() ? null : new Target(null, sample);
        }

        Set<TagKey<Block>> oreTags = new LinkedHashSet<>();
        if (sample instanceof BlockItem blockItem) {
            Block block = blockItem.getBlock();
            Holder<Block> holder = block.builtInRegistryHolder();
            holder.tags().filter(tag -> isOreTag(tag.location())).forEach(oreTags::add);
            if (oreTags.isEmpty() && (holder.is(ALL_ORES) || holder.is(ModTags.Blocks.ECHO_FINDER_TARGETS))) {
                // An ore without a tag of its own: look for exactly that block.
                return new Target(state -> state.is(block), null);
            }
        }
        if (oreTags.isEmpty()) {
            // Not an ore block: go by the item's name. (Redstone dust is a "block item" too, it places the wire.)
            Set<String> materials = new LinkedHashSet<>();
            item.tags().forEach(tag -> {
                for (String prefix : MATERIAL_TAGS) {
                    if (tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith(prefix)) {
                        materials.add(tag.location().getPath().substring(prefix.length()));
                    }
                }
            });
            // Items without a material tag: coal is "coal", raw iron is "raw_iron" -> "iron".
            String path = BuiltInRegistries.ITEM.getKey(sample).getPath();
            materials.add(path.startsWith("raw_") ? path.substring(4) : path);
            for (String material : materials) {
                TagKey<Block> tag = oreTag("/" + material);
                if (BuiltInRegistries.BLOCK.getTag(tag).map(blocks -> blocks.size() > 0).orElse(false)) {
                    oreTags.add(tag);
                }
            }
        }
        if (oreTags.isEmpty()) {
            return null;
        }
        List<TagKey<Block>> tags = List.copyOf(oreTags);
        return new Target(state -> {
            for (TagKey<Block> tag : tags) {
                if (state.is(tag)) {
                    return true;
                }
            }
            return false;
        }, null);
    }

    /** {@code c:ores/diamond} is an ore tag; {@code c:ores} itself and {@code c:ores_in_ground/stone} are not. */
    private static boolean isOreTag(ResourceLocation tag) {
        return tag.getNamespace().equals("c") && tag.getPath().startsWith("ores/");
    }

    private static TagKey<Block> oreTag(String suffix) {
        return BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "ores" + suffix));
    }
}
