package com.jolojo500.echofinders.radar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Server-side search for the blocks an Echo Finder ping should reveal. */
public final class EchoScanner {
    private EchoScanner() {
    }

    /**
     * Finds blocks matching {@code isTarget} within a sphere around {@code origin}.
     * Only loaded chunks are searched, and chunk sections whose palette cannot contain a target are skipped,
     * so a ping costs far less than checking every block in the sphere.
     *
     * @return up to {@code maxResults} positions, nearest first
     */
    public static List<BlockPos> scan(ServerLevel level, BlockPos origin, int radius, int maxResults, Predicate<BlockState> isTarget) {
        List<BlockPos> found = new ArrayList<>();
        long radiusSqr = (long) radius * radius;
        int minY = origin.getY() - radius;
        int maxY = origin.getY() + radius;

        int minChunkX = SectionPos.blockToSectionCoord(origin.getX() - radius);
        int maxChunkX = SectionPos.blockToSectionCoord(origin.getX() + radius);
        int minChunkZ = SectionPos.blockToSectionCoord(origin.getZ() - radius);
        int maxChunkZ = SectionPos.blockToSectionCoord(origin.getZ() + radius);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int index = 0; index < sections.length; index++) {
                    LevelChunkSection section = sections[index];
                    int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
                    if (baseY > maxY || baseY + 15 < minY || section.hasOnlyAir() || !section.maybeHas(isTarget)) {
                        continue;
                    }
                    int baseX = SectionPos.sectionToBlockCoord(chunkX);
                    int baseZ = SectionPos.sectionToBlockCoord(chunkZ);
                    for (int y = 0; y < 16; y++) {
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                if (!isTarget.test(section.getBlockState(x, y, z))) {
                                    continue;
                                }
                                BlockPos pos = new BlockPos(baseX + x, baseY + y, baseZ + z);
                                if (pos.distSqr(origin) <= radiusSqr) {
                                    found.add(pos);
                                }
                            }
                        }
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        return found.size() > maxResults ? List.copyOf(found.subList(0, maxResults)) : found;
    }
}
