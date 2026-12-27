package com.nstut.firstworks;

final class ManualRecipe {
    String recipeId;
    StackPatch components;
    int[] mortarStages;

    boolean crushing(int progress) {
        if (mortarStages == null) return progress < crushes;
        for (int stage : mortarStages) {
            if (progress < Math.abs(stage)) return stage > 0;
            progress -= Math.abs(stage);
        }
        return false;
    }
    String pattern = "AB";
    String catalyst;
    int catalystCount = 1;
    boolean consumeCatalyst;
    boolean catalystTag;

    boolean acceptsCatalyst(String key, int amount) {
        return acceptsCatalyst(key, amount, null);
    }

    boolean acceptsCatalyst(String key, int amount, java.util.function.Predicate<ProcessIngredient> test) {
        return catalyst == null || amount >= catalystCount && (catalystTag
                ? catalystMatches.test(key, test) : catalyst.equals(key));
    }

    java.util.function.BiPredicate<String, java.util.function.Predicate<ProcessIngredient>> catalystMatches =
            (key, test) -> false;
    int minimum, priority;
    int heatTicks;
    boolean stationHeat = true;
    ForgeShape shape;
    String[] stages;

    String stage(int step) {
        return stages == null || stages.length == 0 ? "" : stages[Math.min(Math.max(0, step), stages.length - 1)];
    }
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

    // Loose workpieces preview a no-catalyst recipe they can already satisfy.
    // Once worked, only the saved recipe id can supply their temperature window.
    boolean matchesWorkpiece(String signature) {
        return signature.isEmpty() || actions != null && HeatInventory.signature(this).equals(signature);
    }

    boolean previewOver(ManualRecipe other, int available, String signature) {
        if (!station.equals("stone_anvil") || heatTicks <= 0) return false;
        if (!signature.isEmpty()) {
            int end = signature.lastIndexOf('/', signature.lastIndexOf('/') - 1);
            if (end < 0 || !signature.substring(0, end).equals(recipeId)) return false;
        }
        if (other == null) return true;
        boolean ready = catalyst == null && required <= available;
        boolean previous = other.catalyst == null && other.required <= available;
        return ready != previous ? ready : preferredTo(other);
    }

    boolean preferredForStrike(ManualRecipe other, int available, String action) {
        if (action != null && other != null && priority == other.priority && required == other.required
                && (catalyst == null) == (other.catalyst == null) && actions != null && other.actions != null
                && action.equals(actions[0]) != action.equals(other.actions[0])) return action.equals(actions[0]);
        return preferredTo(other, available);
    }

    // The loom accepts partial loads. Preview the smallest batch until a recipe is affordable.
    boolean preferredTo(ManualRecipe other, int available) {
        if (other == null || !station.equals("loom")) return preferredTo(other);
        if (required == other.required) return recipeId.compareTo(other.recipeId) < 0;
        if (required > available || other.required > available) return required < other.required;
        return required > other.required;
    }

    // When no recipe can run, show the smallest matching batch without reducing slot capacity.
    boolean smallerThan(ManualRecipe other) {
        return other == null || required < other.required || required == other.required && preferredTo(other);
    }

    boolean preferredTo(ManualRecipe other) {
        if (other == null) return true;
        if (station.equals("brick_mold")) return false; // First matching recipe in manager order.
        if (priority != other.priority) return priority > other.priority;
        // The reference quern takes max(priority, id), while workshops order IDs ascending.
        if (station.equals("quern")) return recipeId.compareTo(other.recipeId) > 0;
        if (required != other.required) return required > other.required;
        if ((catalyst != null) != (other.catalyst != null)) return catalyst != null;
        return recipeId.compareTo(other.recipeId) < 0;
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
