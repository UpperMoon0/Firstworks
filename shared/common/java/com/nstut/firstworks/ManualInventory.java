package com.nstut.firstworks;

import java.util.function.Consumer;

abstract class ManualInventory<S> extends ProcessingSlots<S> {
    final S empty;
    S catalyst;
    boolean acceptsCatalyst(String item) { return false; }
    ManualRecipe active(String station, String item, int available) {
        ManualRecipe recipe = select(station, item, available);
        return recipe != null && recipe.acceptsCatalyst(count(catalyst) == 0 ? "" : id(catalyst), count(catalyst))
                ? recipe : null;
    }
    ManualRecipe offered(String station, S stack) { return select(station, id(stack), limit(stack)); }
    boolean offeredCatalyst(S stack) { return acceptsCatalyst(id(stack)); }

    int progress;
    // Runner travel survives collection and the progress reset at the end of a batch.
    int rotationSteps;
    boolean cancelled;
    private long lastWork = Long.MIN_VALUE;
    private long lastCrush = Long.MIN_VALUE;

    ManualInventory(S empty) {
        super(empty);
        this.empty = catalyst = empty;
    }

    ManualRecipe select(String station, String item, int count) {
        return ManualRecipe.select(station, item, count);
    }

    enum Action { NONE, CRUSH, GRIND, LOAD_ONE, LOAD_TWO, LOAD_THREE }

    static Action action(String station, boolean top, double x, double z) {
        if (!top || !"pottery_wheel".equals(station)) return action(top, x, z);
        double dx = x - .5, dz = z - .5;
        double radiusSq = dx * dx + dz * dz;
        return radiusSq <= .18 * .18 ? Action.LOAD_ONE
                : radiusSq <= .36 * .36 ? Action.LOAD_TWO : Action.LOAD_THREE;
    }

    static Action action(boolean top, double x, double z) {
        if (!top) return Action.NONE;
        x -= 0.5;
        z -= 0.5;
        return x * x + z * z <= 0.13 * 0.13 ? Action.CRUSH : Action.GRIND;
    }

    boolean interact(String station, S held, boolean creative, boolean sneak, Action action, long time, Consumer<S> give) {
        boolean bare = count(held) == 0;
        if (count(output) > 0 || (bare && sneak && (count(input) > 0 || count(catalyst) > 0))) {
            if (!bare) return false;
            S taken;
            if (count(output) > 0) {
                taken = output;
                output = empty;
            } else if (count(catalyst) > 0) {
                taken = catalyst;
                catalyst = empty;
            } else {
                taken = input;
                input = empty;
            }
            progress = 0;
            cancelled = false;
            give.accept(taken);
            return true;
        }
        if (cancelled) return false;
        ManualRecipe recipe = count(input) == 0 ? null : active(station, id(input), count(input));
        if (!bare && !(station.equals("brick_mold") && recipe != null)) {
            int offered = 1;
            if (sneak && count(input) == 0 && station.equals("pottery_wheel")) {
                int batch = action == Action.LOAD_THREE ? 3 : action == Action.LOAD_TWO ? 2 : 1;
                if (creative || count(held) >= batch) offered = batch;
            }
            ManualRecipe largest = offered(station, held);
            if (largest != null && count(input) < largest.required && (count(input) == 0 || same(input, held))) {
                offered = Math.min(offered, largest.required - count(input));
                input = copy(held, count(input) + offered);
            } else if (station.equals("pottery_wheel") && offeredCatalyst(held)
                    && (count(catalyst) == 0 || same(catalyst, held)) && count(catalyst) < limit(held)) {
                offered = 1;
                catalyst = copy(held, count(catalyst) + 1);
            } else return false;
            if (!creative) consume(held, offered);
            progress = 0;
            return true;
        }
        if (recipe == null) return false;
        if (station.equals("mortar_and_pestle")) {
            boolean crush = recipe.crushing(progress);
            if (action != (crush ? Action.CRUSH : Action.GRIND) || lastWork == time) return false;
            if (crush && lastCrush != Long.MIN_VALUE && time - lastCrush < 4) return false;
            lastWork = time;
            if (crush) lastCrush = time;
        }
        String eventName = station.equals("mortar_and_pestle") ? "mortarGrinding" : station.equals("quern")
                ? "quernGrinding" : station.equals("brick_mold") ? "brickMolding" : "workshopProcessing";
        if (progress == 0 && event(eventName, true, recipe.recipeId, copy(input, recipe.required),
                result(recipe, recipe.yieldCount), catalyst)) {
            cancelled = true;
            return true;
        }
        int work = station.equals("quern") ? PortSettings.active.quernManualWorkPerCrank : 1;
        if (station.equals("quern")) rotationSteps += work;
        progress += work;
        if (progress >= recipe.crushes + recipe.work) {
            output = result(recipe, recipe.yieldCount);
            S consumed = copy(input, recipe.required);
            consume(input, recipe.required);
            S extra = copy(catalyst, count(catalyst));
            if (recipe.consumeCatalyst) consume(catalyst, recipe.catalystCount);
            if (count(catalyst) == 0) catalyst = empty;
            event(eventName, false, recipe.recipeId, consumed, output, extra);
            if (count(input) == 0) input = empty;
            progress = 0;
        }
        return true;
    }
}
