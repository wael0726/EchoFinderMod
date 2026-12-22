package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.custom.EchoFinderItem;
import com.jolojo500.echofinders.radar.RadarDial;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;
import java.util.function.Consumer;

/**
 * Draws the radar dots on top of the Echo Finder. This is the modern replacement for a BEWLR.
 * <p>
 * How the pieces fit together:
 * <ol>
 *   <li>{@code assets/jolojo500echofinders/items/echofinder.json} says the item is drawn as two layers:
 *       the normal flat texture, then a "special" model of type {@code jolojo500echofinders:echo_radar}.</li>
 *   <li>{@link ClientEvents#registerSpecialModelRenderers} registers that type name and points it at {@link Unbaked}.</li>
 *   <li>The game then calls {@link #extractArgument} (what should be drawn for this stack?) and later
 *       {@link #submit} (draw it) every time the item is shown.</li>
 * </ol>
 * The flat texture is drawn by the game itself, so unlike the 1.21.1 BEWLR nothing here has to draw the base item.
 */
public class EchoRadarRenderer implements SpecialModelRenderer<List<RadarDial.Dot>> {
    /** One texture pixel, in model units (the item is 1 unit wide and 16 pixels wide). */
    private static final float PIXEL = 1.0F / 16.0F;
    /** A flat item is one pixel thick, centred on z = 0.5, so its front face sits at 8.5 pixels. The dots float just above it. */
    private static final float FACE_Z = 8.5F * PIXEL + 0.002F;

    /**
     * Step 1: look at the stack and the player and decide which dots to draw.
     * The game renders in two phases, so everything {@link #submit} needs has to be captured here.
     */
    @Override
    public List<RadarDial.Dot> extractArgument(ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        EchoPing ping = stack.get(ModDataComponents.ECHO_PING);
        Player player = minecraft.player;
        if (ping == null || player == null || minecraft.level == null) {
            return List.of();
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 position = player.getPosition(partialTick);
        float age = ping.age(minecraft.level.getGameTime(), partialTick);
        return RadarDial.layout(ping, position.x, position.y, position.z, player.getViewYRot(partialTick), age, EchoFinderItem.RANGE);
    }

    /** Step 2: draw them. The origin is the item's corner, so the item's face spans 0..1 on x and y. */
    @Override
    public void submit(List<RadarDial.Dot> dots, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor) {
        if (dots == null || dots.isEmpty()) {
            return;
        }
        // debugQuads = plain coloured quads: needs only a position and a colour per corner, blends with alpha
        // and ignores lighting, so the dots glow in the dark.
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
            for (RadarDial.Dot dot : dots) {
                float half = dot.size() / 2.0F;
                // Texture pixels -> model units. Texture y grows downwards, model y grows upwards.
                float left = (dot.x() - half) * PIXEL;
                float right = (dot.x() + half) * PIXEL;
                float top = 1.0F - (dot.y() - half) * PIXEL;
                float bottom = 1.0F - (dot.y() + half) * PIXEL;
                buffer.addVertex(pose, left, bottom, FACE_Z).setColor(dot.argb());
                buffer.addVertex(pose, right, bottom, FACE_Z).setColor(dot.argb());
                buffer.addVertex(pose, right, top, FACE_Z).setColor(dot.argb());
                buffer.addVertex(pose, left, top, FACE_Z).setColor(dot.argb());
            }
        });
    }

    /** The corners of the area this renderer can draw in; the game uses it to size the item in some GUIs. */
    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0.0F, 0.0F, FACE_Z));
        output.accept(new Vector3f(1.0F, 1.0F, FACE_Z));
    }

    /** The JSON side: {@code "model": {"type": "jolojo500echofinders:echo_radar"}} has no settings, so there is nothing to read. */
    public record Unbaked() implements SpecialModelRenderer.Unbaked<List<RadarDial.Dot>> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(Unbaked::new);

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<List<RadarDial.Dot>> bake(SpecialModelRenderer.BakingContext context) {
            return new EchoRadarRenderer();
        }
    }
}
