package com.nstut.firstworks;

import java.util.function.Consumer;

abstract class ManualInventory<S> extends ProcessingSlots<S> {
    private final S empty;
    int progress;
    private long lastWork = Long.MIN_VALUE;
    private long lastCrush = Long.MIN_VALUE;

    ManualInventory(S empty) {
        super(empty);
        this.empty = empty;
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
        if (count(output) > 0 || (bare && sneak && count(input) > 0)) {
            if (!bare) return false;
            S taken;
            if (count(output) > 0) {
                taken = output;
                output = empty;
            } else {
                taken = input;
                input = empty;
            }
            progress = 0;
            give.accept(taken);
            return true;
        }
        ManualRecipe recipe = count(input) == 0 ? null : select(station, id(input), count(input));
        if (!bare && !(station.equals("brick_mold") && recipe != null)) {
            if (count(input) > 0 && !same(input, held)) return false;
            ManualRecipe largest = select(station, id(held), limit(held));
            if (largest == null || count(input) >= largest.required) return false;
            input = copy(held, count(input) + 1);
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
        progress += station.equals("quern") ? 5 : 1;
        if (progress >= recipe.crushes + recipe.work) {
            output = create(recipe.result, recipe.yieldCount);
            consume(input, recipe.required);
            if (count(input) == 0) input = empty;
            progress = 0;
        }
        return true;
    }
}
