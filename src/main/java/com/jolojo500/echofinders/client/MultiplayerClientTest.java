package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** CI only: a client on the test server. Takes screenshots and records frames when the server says so. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class MultiplayerClientTest {
    private static final String ROLE = System.getProperty("echofinders.mptest", "");
    private static final boolean ENABLED = ROLE.equals("viewer") || ROLE.equals("actor");
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static final ArrayDeque<String> SHOTS = new ArrayDeque<>();
    private static int shotDelay;
    private static String recording;
    private static int frame;
    private static int recordedTicks;
    private static int quitIn = -1;

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent.System event) throws Exception {
        String text = event.getMessage().getString();
        if (!ENABLED || !text.startsWith("[mptest] ")) {
            return;
        }
        event.setCanceled(true);
        String[] parts = text.substring("[mptest] ".length()).split(" ");
        Path directory = Minecraft.getInstance().gameDirectory.toPath();
        switch (parts[0]) {
            case "shot" -> {
                if (SHOTS.isEmpty()) {
                    shotDelay = 4;
                }
                SHOTS.add(parts[1]);
            }
            case "rec" -> {
                if (parts[1].equals("on")) {
                    Files.createDirectories(directory.resolve(parts[2]));
                    frame = 0;
                    recordedTicks = 0;
                    recording = parts[2];
                } else if (recording != null) {
                    recording = null;
                    Files.writeString(directory.resolve("fps_mp.txt"),
                            String.format(Locale.ROOT, "%.3f", frame * 20.0 / Math.max(1, recordedTicks)));
                }
            }
            case "quit" -> quitIn = 20;
            default -> {
            }
        }
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        // The window of a headless run never has the focus; without this the pause menu would open.
        minecraft.options.pauseOnLostFocus = false;
        Path directory = minecraft.gameDirectory.toPath();
        if (recording != null) {
            write(directory.resolve(recording).resolve(String.format("f%05d.png", frame++)));
        }
        if (!SHOTS.isEmpty() && --shotDelay <= 0) {
            write(directory.resolve(SHOTS.poll() + ".png"));
            shotDelay = 2;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) throws Exception {
        if (!ENABLED) {
            return;
        }
        if (recording != null) {
            recordedTicks++;
        }
        if (quitIn > 0 && --quitIn == 0) {
            WRITER.shutdown();
            WRITER.awaitTermination(2, TimeUnit.MINUTES);
            Minecraft.getInstance().stop();
        }
    }

    private static void write(Path file) {
        com.mojang.blaze3d.platform.NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        WRITER.execute(() -> {
            try (image) {
                image.writeToFile(file);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }
}
