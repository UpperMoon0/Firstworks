package com.nstut.firstworks;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

final class WoodCompatibility {
    private static final String[] FINISHES = {"bamboo", "cherry", "mangrove", "crimson", "warped"};

    private static String key(String wood, boolean slab) {
        return "firstworks" + Character.toUpperCase(wood.charAt(0)) + wood.substring(1) + (slab ? "Slabs" : "Planks");
    }

    static void registerMaterial(String id, Item item) {
        for (String wood : FINISHES) {
            if (id.equals(wood + "_boards")) OreDictionary.registerOre(key(wood, false), item);
            if (id.equals(wood + "_slats")) OreDictionary.registerOre(key(wood, true), item);
        }
    }

    static void registerBackports() {
        for (String wood : FINISHES) {
            for (boolean slab : new boolean[]{false, true}) {
                String path = wood + (slab ? "_slab" : "_planks");
                for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
                    if (id.getPath().equals(path)) {
                        Item item = ForgeRegistries.ITEMS.getValue(id);
                        if (item != null) OreDictionary.registerOre(key(wood, slab), new ItemStack(item, 1, 0));
                    }
                }
                // Biomes O' Plenty 7.0.1.2445 uses shared IDs. Its item model names are not registry names.
                if (wood.equals("cherry") || wood.equals("mangrove")) {
                    ResourceLocation id = new ResourceLocation("biomesoplenty", slab ? "wood_slab_0" : "planks_0");
                    if (ForgeRegistries.ITEMS.containsKey(id)) {
                        Item item = ForgeRegistries.ITEMS.getValue(id);
                        OreDictionary.registerOre(key(wood, slab), new ItemStack(item, 1, wood.equals("cherry") ? 1 : 6));
                    }
                }
            }
        }
    }

    private WoodCompatibility() {}
}
