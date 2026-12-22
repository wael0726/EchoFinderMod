package com.jolojo500.echofinders.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * The result of one Echo Finder ping, stored on the item stack.
 *
 * @param targets  positions of the detected blocks, nearest first
 * @param pingedAt game time (in ticks) at which the ping was sent
 * @param lifetime how many ticks the ping stays on the dial
 */
public record EchoPing(List<BlockPos> targets, long pingedAt, int lifetime) {
    public static final Codec<EchoPing> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.listOf().fieldOf("targets").forGetter(EchoPing::targets),
            Codec.LONG.fieldOf("pinged_at").forGetter(EchoPing::pingedAt),
            Codec.INT.fieldOf("lifetime").forGetter(EchoPing::lifetime)
    ).apply(instance, EchoPing::new));

    public static final StreamCodec<ByteBuf, EchoPing> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), EchoPing::targets,
            ByteBufCodecs.VAR_LONG, EchoPing::pingedAt,
            ByteBufCodecs.VAR_INT, EchoPing::lifetime,
            EchoPing::new);

    public EchoPing {
        // Data component values must be immutable.
        targets = List.copyOf(targets);
    }

    /** Ticks since the ping was sent. Negative if the clock went backwards (e.g. /time or another world). */
    public float age(long gameTime, float partialTick) {
        return (gameTime - pingedAt) + partialTick;
    }

    public boolean isExpired(long gameTime) {
        long age = gameTime - pingedAt;
        return age < 0 || age >= lifetime;
    }
}
