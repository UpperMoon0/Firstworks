package com.nstut.firstworks;

/** Default sealed water and tannin recipes compiled from the reference datapack. */
final class BarrelRule {
    String recipeId;
    final String ingredient;
    final int count;
    final int fluidCost;
    final boolean needsTannin;
    final boolean brewsTannin;
    final String result;
    final int yield;
    final int ticks;

    BarrelRule(String ingredient, int count, int fluidCost, boolean needsTannin,
               String result, int amount, int ticks, boolean brewsTannin) {
        if (count < 1 || fluidCost < 1 || amount < 1 || ticks < 1) throw new IllegalArgumentException(ingredient);
        this.ingredient = ingredient;
        this.count = count;
        this.fluidCost = fluidCost;
        this.needsTannin = needsTannin;
        this.brewsTannin = brewsTannin;
        this.result = result;
        this.yield = amount;
        this.ticks = ticks;
    }

    static BarrelRule find(String id) {
        for (BarrelRule rule : BarrelData.RECIPES) {
            if (rule.ingredient.equals(id)) return rule;
        }
        return null;
    }

    int batches(int items, int fluid, int space) {
        return Math.min(items / count, Math.min(fluid / fluidCost, space / yield));
    }
}
