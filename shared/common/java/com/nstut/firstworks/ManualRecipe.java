package com.nstut.firstworks;

final class ManualRecipe {
    String recipeId;
    String catalyst;
    int minimum;
    int heatTicks;
    String[] actions;
    final String station, ingredient, result;
    final int required, yieldCount, crushes, work;

    ManualRecipe(String station, String ingredient, int required, String result, int yieldCount, int crushes, int work) {
        this.station = station;
        this.ingredient = ingredient;
        this.required = required;
        this.result = result;
        this.yieldCount = yieldCount;
        this.crushes = crushes;
        this.work = work;
    }

    static ManualRecipe select(String station, String item, int available) {
        ManualRecipe best = null;
        for (ManualRecipe recipe : ManualData.RECIPES) {
            if (recipe.station.equals(station) && recipe.ingredient.equals(item) && recipe.required <= available
                    && (best == null || recipe.required > best.required)) best = recipe;
        }
        return best;
    }
}
