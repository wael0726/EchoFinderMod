package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import com.jolojo500.echofinders.item.ModItems;
import com.jolojo500.echofinders.menu.ModMenuTypes;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BundleItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client-only setup. Nothing outside the {@code client} package may reference these classes: a dedicated server has no renderer. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private EchoFinderRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                // Created on first use: the game's render dispatchers do not exist yet when this event fires.
                if (renderer == null) {
                    renderer = new EchoFinderRenderer();
                }
                return renderer;
            }
        }, ModItems.ECHO_FINDER.get());
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // The bag's model switches to the tied sack once something is inside, the way the vanilla bundle does.
        // The game only knows that "filled" value for its own bundle, so it is registered again for ours.
        event.enqueueWork(() -> ItemProperties.register(ModItems.MALEKIUM_LINED_BAG.get(),
                ResourceLocation.withDefaultNamespace("filled"),
                (stack, level, entity, seed) -> BundleItem.getFullnessDisplay(stack)));
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        // Which screen class shows which menu.
        event.register(ModMenuTypes.ECHO_CALIBRATOR.get(), EchoCalibratorScreen::new);
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        // No item or block points at this model, so the game would not load it on its own.
        event.register(EchoFinderRenderer.BASE_MODEL);
    }
}
