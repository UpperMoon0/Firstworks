package com.nstut.firstworks;

import net.minecraft.world.item.Item;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("firstworks")
public final class Firstworks {
    public Firstworks() {
        DeferredRegister<Item> items = DeferredRegister.create(ForgeRegistries.ITEMS, "firstworks");
        java.util.function.Supplier<Item> fibre = items.register("retted_fibre", () -> new Item(new Item.Properties()));
        java.util.function.Supplier<Item> twine = items.register("twine", () -> new Item(new Item.Properties()));
        items.register("hand_spindle", () -> new HandSpindle(fibre, twine));
        for (String id : Materials.IDS) {
            if (id.equals("retted_fibre") || id.equals("twine")) {
                continue;
            }
            items.register(id, () -> new Item(new Item.Properties()));
        }
        items.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
