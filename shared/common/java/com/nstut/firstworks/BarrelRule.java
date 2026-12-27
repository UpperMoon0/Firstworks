package com.nstut.firstworks;

/** Item and fluid yields are independent and commit together. */
final class BarrelRule {
    static final String WATER = "minecraft:water", TANNIN = "firstworks:tannin_solution";
    String recipeId;
    final String fluid, outputFluid;
    final int produced;
    final boolean sealed, hasItem;
    String byproduct;
    int bonusCount;
    float bonusChance;
    StackPatch components;
    java.util.function.BiPredicate<String, String> fluidTag = (tag, id) -> false;

    String chanceLabel() {
        return new java.math.BigDecimal(Float.toString(bonusChance))
                .movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    boolean accepts(String id) {
        return fluid.startsWith("#") ? fluidTag.test(fluid.substring(1), id) : fluid.equals(id);
    }

    final String ingredient;
    final int count;
    final int fluidCost;
    final String result;
    final int yield;
    final int ticks;

    BarrelRule(String ingredient, int count, int fluidCost, String fluid, String result, int amount,
               int ticks, boolean sealed, String outputFluid, int produced, boolean hasItem) {
        this.fluid = fluid;
        this.outputFluid = outputFluid;
        this.produced = produced;
        this.hasItem = hasItem;
        this.sealed = sealed;
        if (count < 1 || fluidCost < 1 || amount < 1 || ticks < 1) throw new IllegalArgumentException(ingredient);
        this.ingredient = ingredient;
        this.count = count;
        this.fluidCost = fluidCost;
        this.result = result;
        this.yield = hasItem ? amount : produced;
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
