package com.nstut.firstworks;

import com.google.gson.JsonObject;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/** Keep loader-defined predicates intact, including stack-sensitive tests. */
final class NativeIngredient {
    private final Ingredient ingredient;

    NativeIngredient(JsonObject source, com.mojang.serialization.DynamicOps<com.google.gson.JsonElement> ops) {
        JsonObject json = new JsonObject();
        source.entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue()));
        if (!json.has("neoforge:ingredient_type")) json.add("neoforge:ingredient_type", json.remove("type"));
        ingredient = Ingredient.CODEC.parse(ops, json).getOrThrow();
        if (ingredient == null) throw new com.google.gson.JsonParseException("Unknown ingredient " + source);
    }

    boolean matches(ItemStack stack) { return ingredient.test(stack); }

    boolean candidate(String id) {
        return ingredient.items().anyMatch(holder -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(holder.value()).toString().equals(id));
    }
}
