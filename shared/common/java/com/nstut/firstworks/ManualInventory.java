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
    int progress;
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

    enum Action { NONE, CRUSH, GRIND }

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
            ManualRecipe largest = select(station, id(held), limit(held));
            if (largest != null && count(input) < largest.required && (count(input) == 0 || same(input, held))) {
                input = copy(held, count(input) + 1);
            } else if (station.equals("pottery_wheel") && acceptsCatalyst(id(held))
                    && (count(catalyst) == 0 || same(catalyst, held)) && count(catalyst) < limit(held)) {
                catalyst = copy(held, count(catalyst) + 1);
            } else return false;
            if (!creative) consume(held, 1);
            progress = 0;
            return true;
        }
        if (recipe == null) return false;
        if (station.equals("mortar_and_pestle")) {
            boolean crush = progress < recipe.crushes;
            if (action != (crush ? Action.CRUSH : Action.GRIND) || lastWork == time) return false;
            if (crush && lastCrush != Long.MIN_VALUE && time - lastCrush < 4) return false;
            lastWork = time;
            if (crush) lastCrush = time;
        }
        String eventName = station.equals("mortar_and_pestle") ? "mortarGrinding" : station.equals("quern")
                ? "quernGrinding" : station.equals("brick_mold") ? "brickMolding" : "workshopProcessing";
        if (progress == 0 && event(eventName, true, recipe.recipeId, copy(input, recipe.required),
                create(recipe.result, recipe.yieldCount), catalyst)) {
            cancelled = true;
            return true;
        }
        progress += station.equals("quern") ? PortSettings.active.quernManualWorkPerCrank : 1;
        if (progress >= recipe.crushes + recipe.work) {
            output = create(recipe.result, recipe.yieldCount);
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
