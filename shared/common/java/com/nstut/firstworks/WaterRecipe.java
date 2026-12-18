package com.nstut.firstworks;

/** Default sealed, water-only recipes compiled from the reference datapack. */
final class WaterRecipe {
    final String ingredient;
    final int count;
    final int water;
    final String result;
    final int yield;
    final int ticks;

    WaterRecipe(String ingredient, int count, int water, String result, int amount, int ticks) {
        if (count < 1 || water < 1 || amount < 1 || ticks < 1) throw new IllegalArgumentException(ingredient);
        this.ingredient = ingredient;
        this.count = count;
        this.water = water;
        this.result = result;
        this.yield = amount;
        this.ticks = ticks;
    }

    static WaterRecipe find(String id) {
        for (WaterRecipe rule : BarrelData.RECIPES) {
            if (rule.ingredient.equals(id)) return rule;
        }
        return null;
    }

    int batches(int items, int fluid, int space) {
        return Math.min(items / count, Math.min(fluid / water, space / yield));
    }
}
