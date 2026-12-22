package com.jolojo500.echofinders.client;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;

/** Client-only setup. Nothing outside the {@code client} package may reference these classes: a dedicated server has no renderer. */
@EventBusSubscriber(modid = EchoFindersMod.MODID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void registerSpecialModelRenderers(RegisterSpecialModelRendererEvent event) {
        // The name used as "type" in assets/jolojo500echofinders/items/echofinder.json
        event.register(Identifier.fromNamespaceAndPath(EchoFindersMod.MODID, "echo_radar"), EchoRadarRenderer.Unbaked.MAP_CODEC);
    }
}
