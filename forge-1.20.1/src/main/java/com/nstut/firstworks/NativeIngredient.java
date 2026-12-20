package com.nstut.firstworks;

import com.google.gson.JsonObject;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/** Keep loader-defined predicates intact, including stack-sensitive tests. */
final class NativeIngredient {
    private final Ingredient ingredient;

    NativeIngredient(JsonObject source) {
        JsonObject json = new JsonObject();
        source.entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue()));
        if (!json.has("type")) json.add("type", json.remove("neoforge:ingredient_type"));
        ingredient = net.minecraftforge.common.crafting.CraftingHelper.getIngredient(json, false);
        if (ingredient == null) throw new com.google.gson.JsonParseException("Unknown ingredient " + source);
    }

    boolean matches(ItemStack stack) { return ingredient.test(stack); }

    ItemStack[] examples() { return ingredient.getItems(); }

    boolean candidate(String id) {
        for (ItemStack option : ingredient.getItems())
            if (id.equals(WorkshopItems.INSTANCE.id(option))) return true;
        return false;
    }
}
