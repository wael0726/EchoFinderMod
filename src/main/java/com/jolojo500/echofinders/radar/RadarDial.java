package com.jolojo500.echofinders.radar;

import com.jolojo500.echofinders.component.EchoPing;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out which dots to draw on the Echo Finder dial. This class has no rendering code:
 * it turns "where are the targets, where is the player, which way do they face" into a list of
 * coloured squares in texture pixels, and each Minecraft version's renderer only has to draw them.
 * <p>
 * Dial coordinates are the pixels of the 16x16 item texture: x grows to the right, y grows downwards.
 * The top of the dial is whatever the player is looking at.
 */
public final class RadarDial {
    /** Centre of the dial in texture pixels. */
    public static final float CENTER_X = 8.0F;
    public static final float CENTER_Y = 8.0F;
    /** How far from the centre (in texture pixels) a target at the edge of the range is drawn. */
    public static final float RADIUS = 4.5F;

    /** Ticks the echo takes to travel from the centre to the edge of the dial. */
    private static final float SWEEP_TICKS = 12.0F;
    /** Ticks over which the dots fade out at the end of a ping. */
    private static final float FADE_TICKS = 40.0F;
    /** Targets within this many blocks above or below the player count as "same level". */
    private static final double LEVEL_BAND = 3.0;

    private static final int COLOR_PLAYER = 0x2CCDB1;
    private static final int COLOR_LEVEL = 0xFFFFFF;
    private static final int COLOR_ABOVE = 0xFFE14D;
    private static final int COLOR_BELOW = 0xFF7A2E;

    /**
     * One square to draw.
     *
     * @param x    centre, texture pixels from the left edge
     * @param y    centre, texture pixels from the top edge
     * @param size side length in texture pixels
     * @param argb colour, alpha in the top byte
     */
    public record Dot(float x, float y, float size, int argb) {
    }

    private RadarDial() {
    }

    /**
     * @param yawDegrees the player's yaw as Minecraft reports it (0 = south, 90 = west)
     * @param age        ticks since the ping, see {@link EchoPing#age}
     * @param range      distance in blocks that maps to the edge of the dial
     */
    public static List<Dot> layout(EchoPing ping, double playerX, double playerY, double playerZ, float yawDegrees, float age, double range) {
        List<Dot> dots = new ArrayList<>();
        if (age < 0 || age >= ping.lifetime()) {
            return dots;
        }
        float fade = Math.min(1.0F, (ping.lifetime() - age) / FADE_TICKS);
        float sweep = age / SWEEP_TICKS;

        double yaw = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = -Math.cos(yaw);
        double rightZ = -Math.sin(yaw);

        for (BlockPos target : ping.targets()) {
            double dx = target.getX() + 0.5 - playerX;
            double dy = target.getY() + 0.5 - playerY;
            double dz = target.getZ() + 0.5 - playerZ;
            double right = (dx * rightX + dz * rightZ) / range;
            double forward = (dx * forwardX + dz * forwardZ) / range;
            double distance = Math.sqrt(right * right + forward * forward);

            // The echo has not reached this target yet.
            if (distance > sweep) {
                continue;
            }
            float alpha = fade;
            // The player walked away after the ping: pin the dot to the rim and dim it.
            if (distance > 1.0) {
                right /= distance;
                forward /= distance;
                alpha *= 0.45F;
            }
            // Flash when the echo first hits the target, then settle.
            float sinceHit = age - (float) Math.min(distance, 1.0) * SWEEP_TICKS;
            float size = sinceHit < 4.0F ? 1.5F - 0.125F * sinceHit : 1.0F;

            int color = dy > LEVEL_BAND ? COLOR_ABOVE : dy < -LEVEL_BAND ? COLOR_BELOW : COLOR_LEVEL;
            dots.add(new Dot(
                    CENTER_X + (float) right * RADIUS,
                    CENTER_Y - (float) forward * RADIUS,
                    size,
                    withAlpha(color, alpha)));
        }

        // The player, in the middle, pulsing while the ping is alive.
        float pulse = 0.7F + 0.3F * (float) Math.sin(age * 0.35F);
        dots.add(new Dot(CENTER_X, CENTER_Y, 1.0F, withAlpha(COLOR_PLAYER, fade * pulse)));
        return dots;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        return (a << 24) | (rgb & 0xFFFFFF);
    }
}
