package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.registries.IForgeRegistry;

final class FirstworksSounds {
    private static final List<SoundEvent> EVENTS = new ArrayList<>();

    static SoundEvent event(String name) {
        ResourceLocation id = new ResourceLocation("firstworks", name);
        SoundEvent sound = new SoundEvent(id).setRegistryName(id);
        EVENTS.add(sound);
        return sound;
    }

    static void register(IForgeRegistry<SoundEvent> registry) {
        EVENTS.forEach(registry::register);
    }
}
