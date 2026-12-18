package com.nstut.firstworks;

import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("firstworks")
public final class Firstworks {
    public Firstworks(IEventBus bus) {
        DeferredRegister.Items items = DeferredRegister.createItems("firstworks");
        java.util.function.Supplier<Item> fibre = items.registerSimpleItem("retted_fibre");
        java.util.function.Supplier<Item> twine = items.registerSimpleItem("twine");
        items.registerItem("hand_spindle", props -> new HandSpindle(props, fibre, twine));
        for (String id : Materials.IDS) {
            if (id.equals("retted_fibre") || id.equals("twine")) {
                continue;
            }
            items.registerSimpleItem(id);
        }
        items.register(bus);
    }
}
