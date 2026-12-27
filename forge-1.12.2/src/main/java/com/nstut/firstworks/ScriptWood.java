package com.nstut.firstworks;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class ScriptWood {
    static final Map<ResourceLocation, WoodFamily> blocks = new LinkedHashMap<>();

    private static final Map<String, int[]> metadata = new LinkedHashMap<>();
    private static final Map<String, String> logs = new LinkedHashMap<>();

    static void metadata(WoodFamily family, Map<?, ?> properties) {
        family.register();
        metadata.put(family.id, new int[]{number(properties, "planksMeta"), number(properties, "slabMeta")});
        logs.put(family.log + "@" + number(properties, "logMeta"), family.id);
    }

    private static int number(Map<?, ?> values, String key) {
        Object value = values.get(key);
        if (value == null) return 0;
        int meta = new java.math.BigDecimal(value.toString()).intValueExact();
        if (meta < 0 || meta > 32766) throw new IllegalArgumentException(key);
        return meta;
    }

    static String wood(net.minecraft.block.state.IBlockState state, String fallback) {
        net.minecraft.block.Block block = state.getBlock();
        return logs.getOrDefault(block.getRegistryName() + "@" + block.damageDropped(state), fallback);
    }

    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) {
        blocks.forEach((key, family) -> event.getRegistry().register(
                new ItemBlock(ForgeRegistries.BLOCKS.getValue(key)).setRegistryName(key)));
    }

    @SubscribeEvent public static void recipes(RegistryEvent.Register<IRecipe> event) {
        blocks.forEach((key, family) -> {
            if (!family.recipes) return;
            int[] meta = metadata.get(family.id);
            Ingredient planks = ingredient(family.planks, meta[0]);
            Ingredient slab = ingredient(family.slab, meta[1]);
            NonNullList<Ingredient> parts = NonNullList.create();
            boolean loom = key.getPath().endsWith("_loom");
            ItemStack rope = WorkshopItems.INSTANCE.create("firstworks:rope");
            Ingredient binding = loom ? Ingredient.fromStacks(rope)
                    : Ingredient.fromStacks(rope, WorkshopItems.INSTANCE.create("firstworks:crude_cordage"));
            for (char part : (loom ? "PRPSPSP P" : "SPSPRPSPS").toCharArray())
                parts.add(part == 'P' ? planks : part == 'S' ? slab : part == 'R' ? binding : Ingredient.EMPTY);
            ItemStack result = new ItemStack(ForgeRegistries.ITEMS.getValue(key));
            event.getRegistry().register(new ShapedRecipes("", 3, 3, parts, result).setRegistryName(key));
        });
    }

    private static Ingredient ingredient(String id, int meta) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (item == null || item == net.minecraft.init.Items.AIR) throw new IllegalArgumentException(id);
        return Ingredient.fromStacks(new ItemStack(item, 1, meta));
    }
}
