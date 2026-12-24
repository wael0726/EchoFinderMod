package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.block.ModBlocks;
import com.jolojo500.echofinders.event.MalekiumArmorEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.world.item.ItemStackTemplate;
import com.jolojo500.echofinders.block.entity.EchoCalibratorBlockEntity;
import com.jolojo500.echofinders.component.ModDataComponents;
import com.jolojo500.echofinders.radar.EchoTuning;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.List;
import com.jolojo500.echofinders.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** CI only: records one frame per tick of a real ping in a real world, then a left-hand still, then quits. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class RenderSelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("echofinders.selftest");
    private static final int SETUP = 100;
    private static final int EMPTY_FROM = 170;
    private static final int EMPTY_PING = 180;
    private static final int EMPTY_TO = 265;
    private static final int ORES = 272;
    private static final int RECORD_FROM = 300;
    private static final int PING = 320;
    private static final int TURN_FROM = PING + 70;
    private static final int TURN_TO = PING + 130;
    private static final int RECORD_TO = PING + 215;
    private static final int LEFT_SETUP = RECORD_TO + 5;
    private static final int LEFT_SHOT = LEFT_SETUP + 60;
    private static final int CAL_SETUP = LEFT_SHOT + 5;
    private static final int CAL_FILL = CAL_SETUP + 16;
    private static final int CAL_OPEN = CAL_SETUP + 32;
    private static final int CAL_CLOSE = CAL_FILL + 112;
    private static final int CAL_PING = CAL_CLOSE + 25;
    private static final int CAL_END = CAL_PING + 50;
    private static final int ARMOR = CAL_END;
    private static final int ARMOR_END = ARMOR + 182;
    private static final int BAG = ARMOR_END + 3;
    private static final int BAG_END = BAG + 50;
    private static final StringBuffer REPORT = new StringBuffer();
    private static volatile BlockPos calibratorPos;
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();

    private static int titleFrames;
    private static int state;
    private static int ticks;
    private static int frame;
    private static volatile String recording;

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || state != 0 || minecraft.gui.overlay() != null) {
            return;
        }
        if (++titleFrames == 30) {
            minecraft.options.pauseOnLostFocus = false;
            minecraft.options.renderDistance().set(6);
            try {
                Object tutorial = minecraft.getTutorial();
                tutorial.getClass().getMethod("setStep", TutorialSteps.class).invoke(tutorial, TutorialSteps.NONE);
            } catch (ReflectiveOperationException e) {
                System.err.println("selftest: could not switch the tutorial off: " + e);
            }
            state = 1;
            minecraft.createWorldOpenFlows().createFreshLevel("selftest",
                    new LevelSettings("selftest", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(12345L, false, false), WorldPresets::createNormalWorldDimensions, minecraft.gui.screen());
        }
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        String folder = recording;
        if (folder != null) {
            write(Minecraft.getInstance().gameDirectory.toPath().resolve(folder).resolve(String.format("f%05d.png", frame++)), false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) throws Exception {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ENABLED || state == 0 || minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (minecraft.gui.screen() != null && (ticks < CAL_OPEN || ticks > CAL_CLOSE)) {
            minecraft.gui.setScreen(null);
        }
        ticks++;
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (ticks == SETUP) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0.0F, 12.0F);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ECHO_FINDER.get()));
            });
        }
        // After the first ping (which finds nothing): the ores, and a dropped finder floating in view.
        if (ticks == ORES) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                BlockPos origin = player.blockPosition();
                BlockState ore = ModBlocks.MALEKIUM_ORE_BLOCK.get().defaultBlockState();
                BlockState deepslate = ModBlocks.MALEKIUM_DEEPSLATE_BLOCK.get().defaultBlockState();
                level.setBlockAndUpdate(origin.offset(0, 1, 8), ore);
                level.setBlockAndUpdate(origin.offset(2, 0, 31), ore);
                level.setBlockAndUpdate(origin.offset(-20, 10, 0), ore);
                level.setBlockAndUpdate(origin.offset(26, 1, 12), ore);
                level.setBlockAndUpdate(origin.offset(12, -10, -12), deepslate);
                level.setBlockAndUpdate(origin.offset(-9, -7, 22), deepslate);
                ItemEntity dropped = new ItemEntity(level, player.getX() + 1.3, player.getEyeY() - 0.5, player.getZ() + 2.6, new ItemStack(ModItems.ECHO_FINDER.get()));
                dropped.setNoGravity(true);
                dropped.setDeltaMovement(Vec3.ZERO);
                dropped.setNeverPickUp();
                level.addFreshEntity(dropped);
            });
        }
        // A real right-click: hold the use key for one tick.
        if (ticks == EMPTY_PING || ticks == PING || ticks == LEFT_SETUP + 20) {
            minecraft.options.keyUse.setDown(true);
        }
        if (ticks == EMPTY_PING + 1 || ticks == PING + 1 || ticks == LEFT_SETUP + 21) {
            minecraft.options.keyUse.setDown(false);
        }
        if (ticks == EMPTY_FROM - 15) {
            server.execute(() -> server.tickRateManager().setTickRate(5.0F));
        }
        if (ticks == EMPTY_FROM) {
            Files.createDirectories(minecraft.gameDirectory.toPath().resolve("frames_empty"));
            frame = 0;
            recording = "frames_empty";
        }
        if (ticks == EMPTY_TO) {
            recording = null;
            Files.writeString(minecraft.gameDirectory.toPath().resolve("fps_empty.txt"),
                    String.format(Locale.ROOT, "%.3f", frame * 20.0 / (EMPTY_TO - EMPTY_FROM)));
            server.execute(() -> server.tickRateManager().setTickRate(20.0F));
        }
        if (ticks == PING + 150) {
            try {
                Class<?> animation = Class.forName("net.minecraft.world.item.component.SwingAnimation");
                Object standard = null;
                for (java.lang.reflect.Field field : animation.getFields()) {
                    if (java.lang.reflect.Modifier.isStatic(field.getModifiers()) && field.getType() == animation) {
                        standard = field.get(null);
                        break;
                    }
                }
                System.err.println("selftest: swing with " + standard);
                net.minecraft.world.entity.LivingEntity.class.getMethod("swing", InteractionHand.class, animation, boolean.class)
                        .invoke(minecraft.player, InteractionHand.MAIN_HAND, standard, false);
            } catch (Exception e) {
                System.err.println("selftest: could not swing: " + e);
            }
        }
        if (ticks >= TURN_FROM && ticks < TURN_TO) {
            minecraft.player.setYRot(minecraft.player.getYRot() + 90.0F / (TURN_TO - TURN_FROM));
        }
        // Slow the game down while recording: the software renderer is slow, and this gets more frames per tick.
        if (ticks == RECORD_FROM - 20) {
            server.execute(() -> server.tickRateManager().setTickRate(5.0F));
        }
        if (ticks == RECORD_FROM) {
            Files.createDirectories(minecraft.gameDirectory.toPath().resolve("frames"));
            frame = 0;
            recording = "frames";
        }
        if (ticks == RECORD_TO) {
            recording = null;
            Files.writeString(minecraft.gameDirectory.toPath().resolve("fps.txt"),
                    String.format(Locale.ROOT, "%.3f", frame * 20.0 / (RECORD_TO - RECORD_FROM)));
            server.execute(() -> server.tickRateManager().setTickRate(20.0F));
        }
        if (ticks == LEFT_SETUP) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ItemStack stack = new ItemStack(ModItems.ECHO_FINDER.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.OFF_HAND, stack);
            });
        }
        if (ticks == LEFT_SHOT) {
            write(minecraft.gameDirectory.toPath().resolve("left_hand.png"), false);
        }
        if (ticks == CAL_SETUP) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                BlockPos origin = player.blockPosition();
                BlockPos pos = BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(2.5)).add(0.0, -0.6, 0.0));
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                    level.setBlockAndUpdate(near, Blocks.AIR.defaultBlockState());
                }
                level.setBlockAndUpdate(pos, ModBlocks.ECHO_CALIBRATOR.get().defaultBlockState());
                calibratorPos = pos;
                level.setBlockAndUpdate(origin.offset(5, 1, 4), Blocks.DIAMOND_ORE.defaultBlockState());
                level.setBlockAndUpdate(origin.offset(-12, 6, 9), Blocks.DIAMOND_ORE.defaultBlockState());
                level.setBlockAndUpdate(origin.offset(3, -8, -15), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
            });
        }
        if (ticks == CAL_SETUP + 15) {
            write(minecraft.gameDirectory.toPath().resolve("calibrator_block.png"), false);
        }
        if (ticks == CAL_FILL) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                EchoCalibratorBlockEntity calibrator = (EchoCalibratorBlockEntity) player.level().getBlockEntity(calibratorPos);
                calibrator.setItem(EchoCalibratorBlockEntity.SLOT_FINDER, new ItemStack(ModItems.ECHO_FINDER.get()));
                calibrator.setItem(EchoCalibratorBlockEntity.SLOT_SAMPLE, new ItemStack(Items.DIAMOND));
                calibrator.setItem(EchoCalibratorBlockEntity.SLOT_SHARD, new ItemStack(Items.AMETHYST_SHARD, 4));
            });
        }
        if (ticks == CAL_SETUP + 30) {
            write(minecraft.gameDirectory.toPath().resolve("calibrator_block_working.png"), false);
        }
        if (ticks == CAL_OPEN) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.openMenu((MenuProvider) player.level().getBlockEntity(calibratorPos));
            });
        }
        if (ticks == CAL_FILL + 55) {
            REPORT.append("screen while tuning: ").append(minecraft.gui.screen()).append('\n');
            write(minecraft.gameDirectory.toPath().resolve("calibrator_screen.png"), false);
        }
        if (ticks == CAL_FILL + 108) {
            write(minecraft.gameDirectory.toPath().resolve("calibrator_screen_done.png"), false);
        }
        if (ticks == CAL_CLOSE) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                player.closeContainer();
                EchoCalibratorBlockEntity calibrator = (EchoCalibratorBlockEntity) level.getBlockEntity(calibratorPos);
                ItemStack finder = calibrator.removeItemNoUpdate(EchoCalibratorBlockEntity.SLOT_FINDER);
                REPORT.append("after tuning: finder sample = ").append(finder.get(ModDataComponents.ECHO_SAMPLE))
                        .append(", shards left = ").append(calibrator.getItem(EchoCalibratorBlockEntity.SLOT_SHARD).getCount())
                        .append(", sample left = ").append(calibrator.getItem(EchoCalibratorBlockEntity.SLOT_SAMPLE))
                        .append(", block = ").append(level.getBlockState(calibratorPos)).append('\n');
                player.setItemInHand(InteractionHand.MAIN_HAND, finder);
                for (Item item : List.of(Items.DIAMOND, Items.RAW_IRON, Items.IRON_INGOT, Items.COAL, Items.REDSTONE, Items.LAPIS_LAZULI,
                        Items.QUARTZ, Items.EMERALD, Items.RAW_COPPER, Items.GOLD_NUGGET, Items.NETHERITE_SCRAP, Items.NETHERITE_INGOT,
                        Items.ANCIENT_DEBRIS, Items.DEEPSLATE_DIAMOND_ORE, Items.NETHER_QUARTZ_ORE, Items.IRON_HELMET, Items.TURTLE_HELMET,
                        ModItems.MALEKIUM_HELMET.get(), ModItems.MALEKIUM.get(), ModItems.MALEKIUMINGOT.get(),
                        ModBlocks.MALEKIUM_ORE_BLOCK.get().asItem(), ModBlocks.MALEKIUM_BLOCK.get().asItem(), Items.STICK, Items.STONE,
                        Items.AMETHYST_SHARD, Items.IRON_CHESTPLATE, Items.CHEST)) {
                    EchoTuning.Target target = EchoTuning.forSample(item);
                    REPORT.append("sample ").append(BuiltInRegistries.ITEM.getKey(item)).append(" -> ");
                    if (target == null) {
                        REPORT.append("refused");
                    } else if (target.worn() != null) {
                        REPORT.append("players wearing it");
                    } else {
                        List<String> blocks = new ArrayList<>();
                        BuiltInRegistries.BLOCK.forEach(block -> {
                            if (target.blocks().test(block.defaultBlockState())) {
                                blocks.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                            }
                        });
                        REPORT.append("blocks ").append(blocks);
                    }
                    REPORT.append('\n');
                }
                REPORT.append("iron helmet wearers near a lone player: ")
                        .append(EchoTuning.forSample(Items.IRON_HELMET).find(level, player, 40, 32)).append('\n');
            });
        }
        if (ticks == CAL_PING - 5) {
            ItemStack held = minecraft.player.getMainHandItem();
            REPORT.append("held: ").append(held).append('\n');
            for (Component line : held.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)) {
                REPORT.append("tooltip: ").append(line.getString()).append('\n');
            }
        }
        if (ticks == CAL_PING) {
            minecraft.options.keyUse.setDown(true);
        }
        if (ticks == CAL_PING + 1) {
            minecraft.options.keyUse.setDown(false);
        }
        // Breaking the calibrator must drop what is in it (a diamond and three shards are left).
        if (ticks == CAL_PING + 44) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.level().destroyBlock(calibratorPos, false);
            });
        }
        if (ticks == CAL_PING + 48) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                List<String> dropped = new ArrayList<>();
                for (ItemEntity entity : player.level().getEntitiesOfClass(ItemEntity.class, new AABB(calibratorPos).inflate(3.0))) {
                    dropped.add(entity.getItem().toString());
                }
                REPORT.append("dropped when broken: ").append(dropped).append('\n');
            });
        }
        if (ticks == ARMOR) {
            write(minecraft.gameDirectory.toPath().resolve("tuned_ping.png"), false);
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("no armor: knockback resistance = ").append(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE))
                        .append(", sneaking speed = ").append(player.getAttributeValue(Attributes.SNEAKING_SPEED)).append('\n');
                player.getInventory().clearContent();
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MALEKIUM_HELMET.get()));
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.MALEKIUM_CHESTPLATE.get()));
                player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.MALEKIUM_LEGGINGS.get()));
                player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.MALEKIUM_BOOTS.get()));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MALEKIUM_SWORD.get()));
                server.tickRateManager().setTickRate(5.0F);
            });
        }
        if (ticks == ARMOR + 4) {
            Files.createDirectories(minecraft.gameDirectory.toPath().resolve("frames_camo"));
            frame = 0;
            recording = "frames_camo";
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("full set: knockback resistance = ").append(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE))
                        .append(", sneaking speed = ").append(player.getAttributeValue(Attributes.SNEAKING_SPEED)).append('\n');
            });
        }
        if (ticks == ARMOR + 14) {
            write(minecraft.gameDirectory.toPath().resolve("camo_1_before.png"), false);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("before camouflage: invisible flag = ").append(player.isInvisible())
                        .append(", camouflaged = ").append(MalekiumArmorEvents.isCamouflaged(player))
                        .append(", share of the distance mobs see it from = ").append(player.getVisibilityPercent(player.level(), null)).append('\n');
            });
        }
        if (ticks == ARMOR + 84) {
            write(minecraft.gameDirectory.toPath().resolve("camo_2_fading.png"), false);
        }
        if (ticks == ARMOR + 125) {
            write(minecraft.gameDirectory.toPath().resolve("camo_3_camouflaged_front.png"), false);
            REPORT.append("client: invisible flag = ").append(minecraft.player.isInvisible())
                    .append(", looks camouflaged = ").append(MalekiumArmorEvents.standsStillInFullSet(minecraft.player)).append('\n');
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("camouflaged: invisible flag = ").append(player.isInvisible())
                        .append(", camouflaged = ").append(MalekiumArmorEvents.isCamouflaged(player))
                        .append(", share of the distance mobs see it from = ").append(player.getVisibilityPercent(player.level(), null)).append('\n');
            });
        }
        if (ticks == ARMOR + 128) {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (ticks == ARMOR + 136) {
            write(minecraft.gameDirectory.toPath().resolve("camo_4_camouflaged_back.png"), false);
        }
        if (ticks == ARMOR + 138) {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        // One step to the side ends the camouflage.
        if (ticks == ARMOR + 150) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.teleportTo(player.getX() + 0.4, player.getY(), player.getZ());
            });
        }
        if (ticks == ARMOR + 164) {
            write(minecraft.gameDirectory.toPath().resolve("camo_5_after_moving.png"), false);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("after moving: invisible flag = ").append(player.isInvisible())
                        .append(", camouflaged = ").append(MalekiumArmorEvents.isCamouflaged(player))
                        .append(", share of the distance mobs see it from = ").append(player.getVisibilityPercent(player.level(), null)).append('\n');
            });
        }
        if (ticks == ARMOR + 170) {
            recording = null;
            Files.writeString(minecraft.gameDirectory.toPath().resolve("fps_camo.txt"),
                    String.format(Locale.ROOT, "%.3f", frame * 20.0 / 166));
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.level();
                server.tickRateManager().setTickRate(20.0F);
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 260, 0));

                for (Item item : List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.LEATHER_BOOTS, Items.ELYTRA,
                        ModItems.MALEKIUM_HELMET.get(), ModItems.MALEKIUM_CHESTPLATE.get(), ModItems.MALEKIUM_LEGGINGS.get(),
                        ModItems.MALEKIUM_BOOTS.get())) {
                    EchoTuning.Target target = EchoTuning.forSample(item);
                    REPORT.append("armor sample ").append(BuiltInRegistries.ITEM.getKey(item)).append(" -> ")
                            .append(target == null ? "refused" : target.worn() != null ? "players wearing it" : "ore").append('\n');
                }

                FakePlayer carrier = FakePlayerFactory.getMinecraft(level);
                carrier.getInventory().clearContent();
                EchoTuning.Target diamonds = EchoTuning.forSample(Items.DIAMOND);
                EchoTuning.Target iron = EchoTuning.forSample(Items.RAW_IRON);
                EchoTuning.Target malekiumChest = EchoTuning.forSample(ModItems.MALEKIUM_CHESTPLATE.get());
                EchoTuning.Target ironChest = EchoTuning.forSample(Items.IRON_CHESTPLATE);
                rule("carries nothing | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 3));
                rule("carries diamonds | diamond finder", diamonds.shows(carrier));
                rule("carries diamonds | iron finder", iron.shows(carrier));
                rule("carries diamonds | untuned finder", EchoTuning.MALEKIUM.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MALEKIUM_HELMET.get()));
                rule("carries diamonds, wears Malekium helmet | diamond finder", diamonds.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                rule("carries diamonds, wears iron helmet | diamond finder", diamonds.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);

                ItemStack bundle = new ItemStack(Items.BUNDLE);
                bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND)))));
                ItemStack box = new ItemStack(Items.SHULKER_BOX);
                box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
                ItemStack boxWithBundle = new ItemStack(Items.SHULKER_BOX);
                boxWithBundle.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(bundle.copy())));
                carrier.getInventory().clearContent();
                carrier.getInventory().setItem(0, bundle);
                rule("diamond in a bundle | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().setItem(0, box);
                rule("diamond in a shulker box | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().setItem(0, boxWithBundle);
                rule("diamond in a bundle in a shulker box | diamond finder", diamonds.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MALEKIUM_HELMET.get()));
                rule("diamond in a bundle, wears Malekium helmet | diamond finder", diamonds.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);

                ItemStack linedBag = new ItemStack(ModItems.MALEKIUM_LINED_BAG.get());
                linedBag.set(DataComponents.BUNDLE_CONTENTS, bundle.get(DataComponents.BUNDLE_CONTENTS));
                ItemStack boxWithLinedBag = new ItemStack(Items.SHULKER_BOX);
                boxWithLinedBag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(linedBag.copy())));
                carrier.getInventory().clearContent();
                carrier.getInventory().setItem(0, linedBag);
                rule("diamond in a Malekium lined bag | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().setItem(0, boxWithLinedBag);
                rule("diamond in a Malekium lined bag in a shulker box | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().setItem(0, linedBag);
                carrier.getInventory().setItem(1, new ItemStack(Items.DIAMOND));
                rule("diamond in a Malekium lined bag, another diamond next to it | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().clearContent();
                REPORT.append("sample jolojo500echofinders:malekium_lined_bag -> ")
                        .append(EchoTuning.forSample(ModItems.MALEKIUM_LINED_BAG.get()) == null ? "refused" : "accepted").append('\n');

                ItemStack ingot = new ItemStack(ModItems.MALEKIUMINGOT.get());
                REPORT.append("craft: string, leather, Malekium ingot in a column -> ").append(crafted(server, level,
                        net.minecraft.world.item.crafting.CraftingInput.of(1, 3, List.of(new ItemStack(Items.STRING), new ItemStack(Items.LEATHER), ingot.copy())))).append('\n');
                REPORT.append("craft: Malekium ingot, leather, string in a column (wrong order) -> ").append(crafted(server, level,
                        net.minecraft.world.item.crafting.CraftingInput.of(1, 3, List.of(ingot.copy(), new ItemStack(Items.LEATHER), new ItemStack(Items.STRING))))).append('\n');
                REPORT.append("craft: bundle holding a diamond, and a Malekium ingot diagonally below it -> ").append(crafted(server, level,
                        net.minecraft.world.item.crafting.CraftingInput.of(2, 2, List.of(bundle.copy(), ItemStack.EMPTY, ItemStack.EMPTY, ingot.copy())))).append('\n');
                REPORT.append("craft: Malekium ingot, and an empty bundle diagonally below it on the other side -> ").append(crafted(server, level,
                        net.minecraft.world.item.crafting.CraftingInput.of(2, 2, List.of(ItemStack.EMPTY, ingot.copy(), new ItemStack(Items.BUNDLE), ItemStack.EMPTY)))).append('\n');

                carrier.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT));
                rule("carries iron ingots | finder tuned with raw iron", iron.shows(carrier));
                carrier.getInventory().setItem(0, new ItemStack(Items.IRON_CHESTPLATE));
                rule("carries an iron chestplate | finder tuned with raw iron", iron.shows(carrier));
                rule("carries an iron chestplate | iron chestplate finder", ironChest.shows(carrier));
                carrier.getInventory().setItem(0, new ItemStack(Items.DEEPSLATE_DIAMOND_ORE));
                rule("carries deepslate diamond ore | diamond finder", diamonds.shows(carrier));
                carrier.getInventory().setItem(0, new ItemStack(ModItems.MALEKIUMINGOT.get()));
                rule("carries Malekium ingots | untuned finder", EchoTuning.MALEKIUM.shows(carrier));
                carrier.getInventory().clearContent();
                carrier.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIAMOND));
                rule("diamond in the off hand | diamond finder", diamonds.shows(carrier));
                carrier.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

                carrier.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.MALEKIUM_CHESTPLATE.get()));
                rule("wears Malekium chestplate | Malekium chestplate finder", malekiumChest.shows(carrier));
                rule("wears Malekium chestplate | iron chestplate finder", ironChest.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MALEKIUM_HELMET.get()));
                rule("wears Malekium chestplate and helmet | Malekium chestplate finder", malekiumChest.shows(carrier));
                carrier.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                carrier.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                REPORT.append("lone player, diamond finder, carrying diamonds themselves: ");
                player.getInventory().setItem(9, new ItemStack(Items.DIAMOND));
                REPORT.append(diamonds.find(level, player, 3, 32)).append('\n');
            });
        }
        if (ticks == ARMOR + 174) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("Darkness I given for 260 ticks, a few ticks later: ").append(player.getEffect(MobEffects.DARKNESS)).append('\n');
                player.removeEffect(MobEffects.DARKNESS);
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 260, 1));
            });
        }
        if (ticks == ARMOR + 178) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("Darkness II given for 260 ticks, a few ticks later: ").append(player.getEffect(MobEffects.DARKNESS)).append('\n');
                player.removeEffect(MobEffects.DARKNESS);
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 260, 0));
            });
            for (Item item : List.of(ModItems.MALEKIUM_HELMET.get(), ModItems.MALEKIUM_CHESTPLATE.get(), ModItems.MALEKIUM_LEGGINGS.get(),
                    ModItems.MALEKIUM_BOOTS.get())) {
                for (Component line : new ItemStack(item).getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)) {
                    REPORT.append("tooltip: ").append(line.getString()).append('\n');
                }
            }
        }
        if (ticks == ARMOR_END) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                REPORT.append("Darkness I without the helmet, a few ticks later: ").append(player.getEffect(MobEffects.DARKNESS)).append('\n');
            });
        }
        if (ticks == BAG) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.removeAllEffects();
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    player.setItemSlot(slot, ItemStack.EMPTY);
                }
                player.getInventory().clearContent();
                ItemStack filled = new ItemStack(ModItems.MALEKIUM_LINED_BAG.get());
                filled.set(DataComponents.BUNDLE_new BundleContents(List.of(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND, 5)), net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.RAW_IRON, 12)))), new BundleContents(List.of(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND, 5)), net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.RAW_IRON, 12)))));
                ItemStack plain = new ItemStack(Items.BUNDLE);
                plain.set(DataComponents.BUNDLE_new BundleContents(List.of(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND, 5)), net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.RAW_IRON, 12)))), new BundleContents(List.of(net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND, 5)), net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.RAW_IRON, 12)))));
                player.setItemInHand(InteractionHand.MAIN_HAND, filled);
                player.getInventory().setItem(1, new ItemStack(ModItems.MALEKIUM_LINED_BAG.get()));
                player.getInventory().setItem(2, plain);
                player.getInventory().setItem(3, new ItemStack(Items.BUNDLE));
                player.getInventory().setItem(5, filled.copy());
            });
        }
        if (ticks == BAG + 20) {
            net.minecraft.world.item.BundleItem.toggleSelectedItem(minecraft.player.getInventory().getItem(5), 0);
        }
        if (ticks == BAG + 40) {
            for (Component line : minecraft.player.getMainHandItem().getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)) {
                REPORT.append("bag tooltip: ").append(line.getString()).append('\n');
            }
            write(minecraft.gameDirectory.toPath().resolve("bag_in_hand_and_hotbar.png"));
        }
        if (ticks == BAG_END) {
            Files.writeString(minecraft.gameDirectory.toPath().resolve("selftest_report.txt"), REPORT.toString());
            write(minecraft.gameDirectory.toPath().resolve("armor_end.png"), true);
        }
    }

    private static String crafted(net.minecraft.server.MinecraftServer server, ServerLevel level, net.minecraft.world.item.crafting.CraftingInput input) {
        return server.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level)
                .map(recipe -> {
                    ItemStack result = recipe.value().assemble(input);
                    return result + " holding " + result.get(DataComponents.BUNDLE_CONTENTS) + " (recipe " + recipe.id() + ")";
                }).orElse("no recipe");
    }

    private static void rule(String what, boolean shown) {
        REPORT.append("rule: ").append(what).append(" -> ").append(shown ? "shown" : "hidden").append('\n');
    }

    private static void write(Path file, boolean thenStop) {
        Minecraft minecraft = Minecraft.getInstance();
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            WRITER.execute(() -> {
                try (image) {
                    image.writeToFile(file);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            if (thenStop) {
                WRITER.shutdown();
                try {
                    WRITER.awaitTermination(2, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                minecraft.stop();
            }
        });
    }
}
