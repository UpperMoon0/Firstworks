package com.nstut.firstworks;

import java.util.UUID;
import java.util.function.Consumer;

abstract class LoomInventory<S> extends ProcessingSlots<S> {
    private final S empty;
    int passes, packing;
    float shuttle;
    boolean started, cancelled;
    private UUID operator;
    private long lastSample = Long.MIN_VALUE;

    LoomInventory(S empty) {
        super(empty);
        this.empty = empty;
    }

    ManualRecipe recipe(String item) {
        if (!item.equals("minecraft:string") && !item.equals("firstworks:twine")) return null;
        ManualRecipe recipe = new ManualRecipe("loom", item, LoomData.COST, LoomData.RESULT, LoomData.YIELD, 0, LoomData.PASSES);
        recipe.pattern = LoomData.PATTERN;
        return recipe;
    }

    ManualRecipe forStack(S stack) { return recipe(id(stack)); }

    private boolean valid(S stack) {
        return count(stack) > 0 && forStack(stack) != null;
    }

    boolean insert(S stack, boolean creative) {
        if (started || packing > 0 || !valid(stack) || (count(input) > 0 && !same(input, stack))) return false;
        int amount = Math.min(count(stack), limit(stack) - count(input));
        if (amount <= 0) return false;
        input = copy(stack, count(input) + amount);
        cancelled = false;
        if (!creative) consume(stack, amount);
        cue(StationCue.LOOM_LOAD);
        return true;
    }

    boolean collect(boolean withdraw, Consumer<S> give) {
        S taken = withdraw ? input : output;
        if (count(taken) <= 0) return false;
        if (withdraw) {
            input = empty;
            cancelled = false;
            restore(0, 0, 0, false);
            cue(StationCue.WITHDRAW);
        } else {
            output = empty;
        }
        give.accept(taken);
        return true;
    }

    private boolean ready() {
        ManualRecipe recipe = count(input) > 0 ? forStack(input) : null;
        if (recipe == null || count(input) < recipe.required) return false;
        return count(output) == 0 || (same(output, result(recipe, 1))
                && count(output) + recipe.yieldCount <= limit(output));
    }

    boolean gripping(UUID player) { return player.equals(operator); }

    // Coordinates are obtained from a server ray hit in the loom's local frame.
    boolean guide(UUID player, long now, double x, double y, double z) {
        return guide(player, now, x, y, z, false);
    }

    boolean guide(UUID player, long now, double x, double y, double z, boolean assisted) {
        validateBatch();
        if (!ready() || lastSample == now || !Double.isFinite(x + y + z)
                || x < 0 || x > 1 || y < .1 || y > 1 || z < 0 || z > .4) return false;
        if (operator != null && !operator.equals(player) && now - lastSample > 5) operator = null;
        if (operator == null) {
            if (Math.abs(x - (.3 + .4 * shuttle)) > 3.6 / 16 || y < .5 || y > .625) return false;
        } else if (!operator.equals(player)) return false;
        operator = player;
        lastSample = now;
        if (packing > 0) return false;
        if (cancelled) return false;
        if (!started) {
            ManualRecipe recipe = forStack(input);
            if (event("loomWeaving", true, recipe.recipeId, copy(input, recipe.required),
                    result(recipe, recipe.yieldCount), empty)) {
                cancelled = true;
                return true;
            }
        }
        started = true;
        float target = assisted ? (passes % 2 == 0 ? 1 : 0) : (float) ((x - .3) / .4);
        if (target < .05F) target = 0;
        if (target > .95F) target = 1;
        shuttle += Math.max(-.125F, Math.min(.125F, target - shuttle));
        if (shuttle == (passes % 2 == 0 ? 1 : 0)) {
            packing = 6;
            cue(StationCue.STROKE);
        }
        return true;
    }

    void release(UUID player) {
        if (player.equals(operator)) operator = null;
    }

    boolean tick() {
        if ((started || cancelled) && !validateBatch()) return true;
        if (packing == 0) return false;
        if (--packing == 0 && ready() && ++passes >= forStack(input).work) {
            ManualRecipe recipe = forStack(input);
            S consumed = copy(input, recipe.required);
            consume(input, recipe.required);
            if (count(input) == 0) input = empty;
            output = result(recipe, count(output) + recipe.yieldCount);
            event("loomWeaving", false, recipe.recipeId, consumed, copy(output, recipe.yieldCount), empty);
            restore(0, 0, 0, false);
        }
        return true;
    }

    private boolean validateBatch() {
        ManualRecipe recipe = count(input) == 0 ? null : forStack(input);
        boolean changed = changedRecipe(recipe);
        if (!started && !cancelled) return true;
        if (!changed && ready() && passes < recipe.work) return true;
        cancelled = false;
        restore(0, 0, 0, false);
        return false;
    }

    void restore(int completed, int remaining, float position, boolean active) {
        operator = null;
        lastSample = Long.MIN_VALUE;
        // Block entities deserialize before they have a level and its recipe manager.
        started = active && count(input) > 0 && completed >= 0 && Float.isFinite(position);
        passes = started ? completed : 0;
        shuttle = started ? Math.max(0, Math.min(1, position)) : 0;
        packing = started && shuttle == (passes % 2 == 0 ? 1 : 0) ? Math.max(0, Math.min(6, remaining)) : 0;
    }
}
