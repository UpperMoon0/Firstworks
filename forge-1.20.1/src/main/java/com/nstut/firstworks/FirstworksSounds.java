package com.nstut.firstworks;

import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

final class FirstworksSounds {
    private static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "firstworks");

    static SoundEvent event(String name) {
        SoundEvent sound = SoundEvent.createVariableRangeEvent(new ResourceLocation("firstworks", name));
        EVENTS.register(name, () -> sound);
        return sound;
    }

    static void register(IEventBus bus) {
        SoundBank.init();
        EVENTS.register(bus);
    }
}
