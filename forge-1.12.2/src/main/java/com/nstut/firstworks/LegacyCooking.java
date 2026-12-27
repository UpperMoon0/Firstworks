package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.oredict.OreDictionary;

/** Match campfire and furnace inputs after the ore dictionary is populated. */
final class LegacyCooking {
    private static final Gson GSON = new Gson();
    private static final List<LegacyCooking> RECIPES = new ArrayList<>();
    final String input, ore, output;
    final int count, duration;
    final float experience;
    final boolean smelt, smoking;

    static {
        for (String id : read("index", String[].class)) RECIPES.add(new LegacyCooking(read(id, JsonObject.class)));
    }

    private static <T> T read(String name, Class<T> type) {
        String path = "/assets/firstworks/cooking/" + name + ".json";
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                LegacyCooking.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, type);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private LegacyCooking(JsonObject data) {
        smoking = "minecraft:smoking".equals(data.get("type").getAsString());
        smelt = "minecraft:smelting".equals(data.get("type").getAsString());
        JsonObject ingredient = data.getAsJsonObject("ingredient");
        input = ingredient.has("item") ? ingredient.get("item").getAsString() : null;
        ore = input == null ? ingredient.get("ore").getAsString() : null;
        JsonObject result = data.getAsJsonObject("result");
        output = result.get("id").getAsString();
        count = result.has("count") ? result.get("count").getAsInt() : 1;
        duration = data.get("cookingtime").getAsInt();
        experience = data.get("experience").getAsFloat();
        if (duration <= 0 || count < 1 || count > 64) throw new IllegalArgumentException(output);
    }

    static void applyMasonry(PortSettings settings, Map<ItemStack, ItemStack> smelting) {
        if (settings.enableMetalCastingProgression) smelting.entrySet().removeIf(entry ->
                (entry.getKey().getItem() == net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.IRON_ORE)
                        && entry.getValue().getItem() == net.minecraft.init.Items.IRON_INGOT)
                || (entry.getKey().getItem() == net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.GOLD_ORE)
                        && entry.getValue().getItem() == net.minecraft.init.Items.GOLD_INGOT));
        if (!settings.enableMasonryProgression) return;
        smelting.entrySet().removeIf(entry ->
                entry.getKey().getItem() == net.minecraft.init.Items.CLAY_BALL
                        && entry.getValue().getItem() == net.minecraft.init.Items.BRICK);
    }

    private Iterable<ItemStack> inputs() {
        return ore != null ? OreDictionary.getOres(ore, false)
                : Collections.singletonList(WorkshopItems.INSTANCE.create(input));
    }

    ItemStack result() {
        ItemStack stack = WorkshopItems.INSTANCE.create(output);
        if (stack.isEmpty()) throw new IllegalStateException("Missing cooking result " + output);
        stack.setCount(count);
        return stack;
    }

    static void registerSmelting() {
        for (LegacyCooking recipe : RECIPES) {
            if (!recipe.smelt) continue;
            for (ItemStack stack : recipe.inputs()) {
                if (stack.isEmpty()) throw new IllegalStateException("Missing input for " + recipe.output);
                GameRegistry.addSmelting(stack.copy(), recipe.result(), recipe.experience);
            }
        }
    }

    static LegacyCooking campfire(ItemStack stack) { return find(stack, false); }

    static LegacyCooking find(ItemStack stack, boolean smoking) {
        String id = WorkshopItems.INSTANCE.id(stack);
        for (LegacyCooking recipe : RECIPES) {
            if (recipe.smelt || recipe.smoking != smoking) continue;
            if (recipe.input != null) {
                if (recipe.input.equals(id)) return recipe;
            } else {
                for (ItemStack candidate : recipe.inputs())
                    if (OreDictionary.itemMatches(candidate, stack, false)) return recipe;
            }
        }
        return null;
    }
}
