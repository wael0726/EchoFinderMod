package com.jolojo500.echofinders.sound;

import com.jolojo500.echofinders.EchoFindersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** The mod's own sounds. Which sound files each one plays is listed in assets/jolojo500echofinders/sounds.json. */
public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, EchoFindersMod.MODID);

    /**
     * The answer to a ping that found something. It plays one fixed vanilla sound file (amethyst step 14): the
     * vanilla "amethyst step" sound would pick one of fourteen files at random.
     */
    public static final Supplier<SoundEvent> ECHO_FINDER_ANSWER = register("echo_finder_answer");

    private static Supplier<SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(EchoFindersMod.MODID, name)));
    }
}
