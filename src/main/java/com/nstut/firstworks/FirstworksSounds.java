package com.nstut.firstworks;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class FirstworksSounds {
    private static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, "firstworks");

    static SoundEvent event(String name) {
        SoundEvent sound = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("firstworks", name));
        EVENTS.register(name, () -> sound);
        return sound;
    }

    static void register(IEventBus bus) {
        SoundBank.init();
        EVENTS.register(bus);
    }
}
