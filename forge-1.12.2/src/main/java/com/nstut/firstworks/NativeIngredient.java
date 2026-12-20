package com.nstut.firstworks;

import com.google.gson.JsonObject;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;

/** Keep loader-defined predicates intact, including stack-sensitive tests. */
final class NativeIngredient {
    private final JsonObject source;
    private Ingredient ingredient;

    NativeIngredient(JsonObject source) { this.source = source; }

    // Config loads during preInit, before Forge has registered the recipe factories.
    private synchronized Ingredient ingredient() {
        if (ingredient != null) return ingredient;
        JsonObject json = new JsonObject();
        source.entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue()));
        if (!json.has("type")) json.add("type", json.remove("neoforge:ingredient_type"));
        ingredient = net.minecraftforge.common.crafting.CraftingHelper.getIngredient(json,
                new net.minecraftforge.common.crafting.JsonContext("firstworks"));
        if (ingredient == null) throw new com.google.gson.JsonParseException("Unknown ingredient " + source);
        return ingredient;
    }

    boolean matches(ItemStack stack) { return ingredient().apply(stack); }

    ItemStack[] examples() { return ingredient().getMatchingStacks(); }

    boolean candidate(String id) {
        for (ItemStack option : ingredient().getMatchingStacks())
            if (id.equals(WorkshopItems.INSTANCE.id(option))) return true;
        return false;
    }
}
