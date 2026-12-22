package com.jolojo500.echofinders.radar;

import com.jolojo500.echofinders.component.EchoPing;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Works out what to draw on the Echo Finder dial. This class has no rendering code:
 * it turns "where are the targets, where is the player, which way do they face" into a list of
 * coloured quads in texture pixels, and each Minecraft version's renderer only has to draw them.
 * <p>
 * Dial coordinates are the pixels of the 16x16 item texture: x grows to the right, y grows downwards.
 * The top of the dial is whatever the player is looking at.
 * <p>
 * A ping plays out in three parts, after a short wait ({@link #START_DELAY}):
 * <ol>
 *   <li>the echo leaves the centre as an expanding ring and reaches the rim after {@link #SWEEP_TICKS};</li>
 *   <li>each target it passes answers with rings that close in on it, and the dot settles when they land;</li>
 *   <li>everything fades out over the last {@link #FADE_TICKS} of the ping.</li>
 * </ol>
 */
public final class RadarDial {
    /** Centre of the dial in texture pixels. */
    public static final float CENTER_X = 8.0F;
    public static final float CENTER_Y = 8.0F;
    /** How far from the centre (in texture pixels) a target at the edge of the range is drawn. */
    public static final float RADIUS = 4.5F;
    /** Nothing is drawn further than this from the centre, so rings do not spill onto the item's frame. */
    private static final float FACE_RADIUS = RADIUS + 0.6F;

    /** Ticks before anything shows. Using an item makes the hand dip for a moment; the echo waits until it is back up. */
    private static final float START_DELAY = 4.0F;
    /** Ticks the echo takes to travel from the centre to the edge of the dial. */
    private static final float SWEEP_TICKS = 12.0F;
    /** Ticks over which everything fades out at the end of a ping. */
    private static final float FADE_TICKS = 40.0F;
    /** Targets within this many blocks above or below the player count as "same level". */
    private static final double LEVEL_BAND = 3.0;

    /** Rings that close in on a target when the echo reaches it. */
    private static final int RIPPLE_RINGS = 2;
    /** Ticks one ring takes to close in. */
    private static final float RIPPLE_TICKS = 10.0F;
    /** Ticks between one ring and the next. */
    private static final float RIPPLE_GAP = 5.0F;
    /** Radius a ring starts at and the radius it lands on, in texture pixels. */
    private static final float RIPPLE_FROM = 2.6F;
    private static final float RIPPLE_TO = 0.55F;
    private static final float RING_THICKNESS = 0.28F;
    /** Ticks the dot stays enlarged after the first ring lands on it. */
    private static final float POP_TICKS = 4.0F;

    private static final int COLOR_PLAYER = 0x2CCDB1;
    private static final int COLOR_LEVEL = 0xFFFFFF;
    private static final int COLOR_ABOVE = 0xFFE14D;
    private static final int COLOR_BELOW = 0xFF7A2E;

    /**
     * One four-cornered shape to draw, corners in order around the shape, in texture pixels.
     *
     * @param argb colour, alpha in the top byte
     */
    public record Quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
    }

    private RadarDial() {
    }

    /**
     * @param yawDegrees the player's yaw as Minecraft reports it (0 = south, 90 = west)
     * @param age        ticks since the ping, see {@link EchoPing#age}
     * @param range      distance in blocks that maps to the edge of the dial
     * @return the quads to draw, back to front
     */
    public static List<Quad> layout(EchoPing ping, double playerX, double playerY, double playerZ, float yawDegrees, float age, double range) {
        List<Quad> rings = new ArrayList<>();
        List<Quad> dots = new ArrayList<>();
        float elapsed = age - START_DELAY;
        if (elapsed < 0 || age >= ping.lifetime()) {
            return rings;
        }
        float fade = Math.min(1.0F, (ping.lifetime() - age) / FADE_TICKS);
        float sweep = elapsed / SWEEP_TICKS;

        // The echo itself, travelling outwards and thinning out as it goes.
        if (sweep < 1.0F) {
            ring(rings, CENTER_X, CENTER_Y, sweep * FACE_RADIUS, RING_THICKNESS, 28, withAlpha(COLOR_PLAYER, fade * 0.55F * (1.0F - sweep)));
        }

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
            float x = CENTER_X + (float) right * RADIUS;
            float y = CENTER_Y - (float) forward * RADIUS;
            int color = dy > LEVEL_BAND ? COLOR_ABOVE : dy < -LEVEL_BAND ? COLOR_BELOW : COLOR_LEVEL;
            float sinceHit = elapsed - (float) Math.min(distance, 1.0) * SWEEP_TICKS;

            // Rings closing in on the target, one after the other, brighter as they get closer.
            for (int i = 0; i < RIPPLE_RINGS; i++) {
                float progress = (sinceHit - i * RIPPLE_GAP) / RIPPLE_TICKS;
                if (progress >= 0.0F && progress < 1.0F) {
                    float eased = 1.0F - (1.0F - progress) * (1.0F - progress);
                    float radius = RIPPLE_FROM + (RIPPLE_TO - RIPPLE_FROM) * eased;
                    ring(rings, x, y, radius, RING_THICKNESS, 16, withAlpha(color, alpha * (0.15F + 0.75F * progress)));
                }
            }

            // The dot grows in while the first ring closes, jumps when it lands, then settles.
            float landed = sinceHit - RIPPLE_TICKS;
            float size;
            if (landed < 0.0F) {
                float progress = sinceHit / RIPPLE_TICKS;
                size = 0.4F + 0.6F * progress;
                alpha *= 0.3F + 0.7F * progress;
            } else if (landed < POP_TICKS) {
                size = 1.6F - 0.6F * landed / POP_TICKS;
            } else {
                size = 1.0F;
            }
            square(dots, x, y, size, withAlpha(color, alpha));
        }

        // The player, in the middle, pulsing while the ping is alive.
        float pulse = 0.7F + 0.3F * (float) Math.sin(elapsed * 0.35F);
        square(dots, CENTER_X, CENTER_Y, 1.0F, withAlpha(COLOR_PLAYER, fade * pulse));

        rings.addAll(dots);
        return rings;
    }

    private static void square(List<Quad> out, float x, float y, float size, int argb) {
        float half = size / 2.0F;
        out.add(new Quad(x - half, y - half, x + half, y - half, x + half, y + half, x - half, y + half, argb));
    }

    /** A circle outline made of short straight pieces. Pieces that would leave the dial face are left out. */
    private static void ring(List<Quad> out, float x, float y, float radius, float thickness, int pieces, int argb) {
        float inner = Math.max(0.0F, radius - thickness / 2.0F);
        float outer = radius + thickness / 2.0F;
        for (int i = 0; i < pieces; i++) {
            double from = Math.PI * 2.0 * i / pieces;
            double to = Math.PI * 2.0 * (i + 1) / pieces;
            double middle = (from + to) / 2.0;
            float middleX = x + radius * (float) Math.cos(middle) - CENTER_X;
            float middleY = y + radius * (float) Math.sin(middle) - CENTER_Y;
            if (middleX * middleX + middleY * middleY > FACE_RADIUS * FACE_RADIUS) {
                continue;
            }
            float cosFrom = (float) Math.cos(from);
            float sinFrom = (float) Math.sin(from);
            float cosTo = (float) Math.cos(to);
            float sinTo = (float) Math.sin(to);
            out.add(new Quad(
                    x + inner * cosFrom, y + inner * sinFrom,
                    x + outer * cosFrom, y + outer * sinFrom,
                    x + outer * cosTo, y + outer * sinTo,
                    x + inner * cosTo, y + inner * sinTo,
                    argb));
        }
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        return (a << 24) | (rgb & 0xFFFFFF);
    }
}
