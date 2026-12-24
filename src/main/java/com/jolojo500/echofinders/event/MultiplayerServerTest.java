package com.jolojo500.echofinders.event;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.component.EchoPing;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * CI only: on a dedicated server with two real clients ("Viewer" and "Actor"), stages the camouflage and the
 * finder checks, tells the clients when to take screenshots, writes a report and stops the server.
 */
@EventBusSubscriber(modid = EchoFindersMod.MODID)
public class MultiplayerServerTest {
    private static final boolean ENABLED = "server".equals(System.getProperty("echofinders.mptest"));
    private static final int SETTLE = 160;
    private static final StringBuilder REPORT = new StringBuilder();
    private static int waited;
    private static int ticks = -1;
    private static BlockPos base;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) throws Exception {
        if (!ENABLED) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerPlayer viewer = server.getPlayerList().getPlayerByName("Viewer");
        ServerPlayer actor = server.getPlayerList().getPlayerByName("Actor");
        if (viewer == null || actor == null) {
            return;
        }
        if (ticks < 0) {
            // Both are in: give the clients time to load the world.
            if (++waited < SETTLE) {
                return;
            }
            ticks = 0;
        }
        ServerLevel level = server.overworld();
        int t = ticks++;

        if (t == 0) {
            run(server, "kill @e[type=!player]");
            run(server, "time set noon");
            run(server, "weather clear");
            BlockPos spawn = level.getRespawnData().pos();
            base = new BlockPos(spawn.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ()), spawn.getZ());
            for (ServerPlayer player : List.of(viewer, actor)) {
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
            }
            place(level, viewer, 0.5, 4.5, 180.0F, 9.0F);
            place(level, actor, 0.5, 0.5, 0.0F, 0.0F);
            wearSet(actor, true);
            actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MALEKIUM_SWORD.get()));
            REPORT.append("players online: ").append(server.getPlayerList().getPlayerCount())
                    .append(", standing at ").append(base).append('\n');
        }
        // A small step, so that the five seconds of standing still start now.
        if (t == 60) {
            place(level, actor, 0.5, 0.45, 0.0F, 0.0F);
            server.tickRateManager().setTickRate(5.0F);
        }
        if (t == 64) {
            tell(viewer, "rec on frames_mp");
        }
        if (t == 72) {
            tell(viewer, "shot mp_1_before");
            tell(actor, "shot mp_1_before_own_view");
            state(actor, "standing still for 0.6 s");
        }
        if (t == 140) {
            tell(viewer, "shot mp_2_fading");
            state(actor, "standing still for 4 s");
        }
        if (t == 176) {
            tell(viewer, "shot mp_3_camouflaged");
            tell(actor, "shot mp_3_camouflaged_own_view");
            state(actor, "standing still for 5.8 s");
        }
        if (t == 186) {
            place(level, actor, 0.9, 0.45, 0.0F, 0.0F);
        }
        if (t == 196) {
            tell(viewer, "shot mp_4_after_moving");
            state(actor, "half a second after moving");
        }
        if (t == 202) {
            tell(viewer, "rec off");
            server.tickRateManager().setTickRate(20.0F);
        }

        // The finder checks: the actor 20 blocks in front of the viewer, the viewer holding a tuned finder.
        if (t == 206) {
            place(level, actor, 0.5, -15.5, 0.0F, 0.0F);
            actor.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            actor.getInventory().setItem(12, new ItemStack(Items.DIAMOND, 5));
            viewer.setItemInHand(InteractionHand.MAIN_HAND, finder(Items.DIAMOND));
        }
        if (t == 220) {
            ping(viewer, actor, "diamond finder | actor carries 5 diamonds and wears the full set with the helmet");
        }
        if (t == 245) {
            tell(viewer, "shot mp_5_finder_shows_diamond_carrier_with_helmet");
        }
        if (t == 270) {
            ItemStack bag = new ItemStack(ModItems.MALEKIUM_LINED_BAG.get());
            bag.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND, 5)))));
            actor.getInventory().clearContent();
            actor.getInventory().setItem(12, bag);
            actor.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
        if (t == 275) {
            ping(viewer, actor, "diamond finder | actor carries a Malekium lined bag with 5 diamonds in it, helmet off");
        }
        if (t == 300) {
            tell(viewer, "shot mp_6_finder_lined_bag_hides_diamonds");
        }
        if (t == 325) {
            ItemStack bundle = new ItemStack(Items.BUNDLE);
            bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND, 5)))));
            actor.getInventory().clearContent();
            actor.getInventory().setItem(12, bundle);
        }
        if (t == 330) {
            ping(viewer, actor, "diamond finder | actor carries a bundle with diamonds in it, helmet off");
        }
        if (t == 355) {
            tell(viewer, "shot mp_7_finder_shows_bundle_carrier");
        }
        if (t == 380) {
            actor.getInventory().clearContent();
            BlockPos chest = base.offset(8, 0, -6);
            level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            if (level.getBlockEntity(chest) instanceof ChestBlockEntity entity) {
                entity.setItem(0, new ItemStack(Items.DIAMOND, 8));
            }
        }
        if (t == 385) {
            ping(viewer, actor, "diamond finder | actor carries nothing, a chest with 8 diamonds stands 13 blocks away");
        }
        if (t == 410) {
            tell(viewer, "shot mp_8_finder_and_chest");
        }
        if (t == 435) {
            wearSet(actor, true);
            viewer.setItemInHand(InteractionHand.MAIN_HAND, finder(ModItems.MALEKIUM_CHESTPLATE.get()));
        }
        if (t == 440) {
            ping(viewer, actor, "Malekium chestplate finder | actor wears the full set with the helmet");
        }
        if (t == 465) {
            tell(viewer, "shot mp_9_finder_shows_chestplate_wearer");
        }
        if (t == 490) {
            Files.writeString(Path.of("mp_report.txt"), REPORT.toString());
            tell(viewer, "quit");
            tell(actor, "quit");
        }
        if (t == 560) {
            Files.writeString(Path.of("mp_done.txt"), "done");
            server.halt(false);
        }
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Offsets are from the test spot: x to the east, z to the south. */
    private static void place(ServerLevel level, ServerPlayer player, double dx, double dz, float yaw, float pitch) {
        player.teleportTo(level, base.getX() + dx, base.getY(), base.getZ() + dz, java.util.Set.of(), yaw, pitch, true);
    }

    private static void wearSet(ServerPlayer player, boolean helmet) {
        player.setItemSlot(EquipmentSlot.HEAD, helmet ? new ItemStack(ModItems.MALEKIUM_HELMET.get()) : ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.MALEKIUM_CHESTPLATE.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.MALEKIUM_LEGGINGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.MALEKIUM_BOOTS.get()));
    }

    private static ItemStack finder(Item sample) {
        ItemStack finder = new ItemStack(ModItems.ECHO_FINDER.get());
        finder.set(ModDataComponents.ECHO_SAMPLE, sample.builtInRegistryHolder());
        return finder;
    }

    private static void ping(ServerPlayer viewer, ServerPlayer actor, String what) {
        Object result = viewer.gameMode.useItem(viewer, viewer.level(), viewer.getMainHandItem(), InteractionHand.MAIN_HAND);
        EchoPing ping = viewer.getMainHandItem().get(ModDataComponents.ECHO_PING);
        List<String> found = new ArrayList<>();
        if (ping != null) {
            for (BlockPos pos : ping.targets()) {
                found.add(pos.equals(actor.blockPosition()) ? "the actor at " + pos.toShortString() : "something at " + pos.toShortString());
            }
        }
        REPORT.append("ping: ").append(what).append(" -> ").append(found.isEmpty() ? "nothing found" : found)
                .append(" (use result ").append(result).append(")\n");
    }

    private static void state(ServerPlayer actor, String when) {
        REPORT.append("actor, ").append(when).append(": invisible flag = ").append(actor.isInvisible())
                .append(", camouflaged = ").append(MalekiumArmorEvents.isCamouflaged(actor)).append('\n');
    }

    private static void tell(ServerPlayer player, String command) {
        player.sendSystemMessage(Component.literal("[mptest] " + command));
    }
}
