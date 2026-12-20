package com.nstut.firstworks;

/** The loader adapter owns the two actual item stacks, preserving tags and components. */
final class BarrelProcess {
    static final int CAPACITY = 4000;
    // Opaque native NBT copy or immutable component patch. Recipe outputs are plain fluids.
    Object inputData;
    int water;
    int tannin;
    int brewed;
    int progress;
    boolean cancelled;
    int other;
    String otherId = "", outputId = BarrelRule.TANNIN;
    String activeRecipe = "";

    boolean customDrain() {
        String id = fluid(brewed > 0);
        return !BarrelRule.WATER.equals(id) && !BarrelRule.TANNIN.equals(id)
                || brewed > 0 && BarrelRule.WATER.equals(id);
    }

    String fluid(boolean output) {
        if (output) return outputId;
        return other > 0 ? otherId : tannin > 0 ? BarrelRule.TANNIN : BarrelRule.WATER;
    }

    void restoreFluids(String input, int volume, String output, String recipe) {
        if (!input.isEmpty() && water + tannin == 0) {
            otherId = input;
            other = Math.max(0, Math.min(volume, CAPACITY - brewed));
        }
        outputId = output.isEmpty() ? BarrelRule.TANNIN : output;
        activeRecipe = recipe;
    }


    int freeSpace() { return CAPACITY - water - tannin - brewed - other; }

    int amount(boolean output) { return output ? brewed : water + tannin + other; }

    int transfer(boolean output, boolean solution, boolean insert, int requested, boolean execute) {
        return transfer(output, solution ? BarrelRule.TANNIN : BarrelRule.WATER, insert, requested, execute);
    }

    int transfer(boolean output, String id, boolean insert, int requested, boolean execute) {
        return transfer(output, id, insert, requested, execute, null);
    }

    int transfer(boolean output, String id, boolean insert, int requested, boolean execute, Object data) {
        if (output && data != null || !output && amount(false) > 0 && !java.util.Objects.equals(inputData, data)) return 0;
        if (requested <= 0 || id.isEmpty() || (output && insert)) return 0;
        if (amount(output) > 0 && !id.equals(fluid(output))) return 0;
        int moved = Math.min(requested, insert ? freeSpace() : amount(output));
        if (execute && moved > 0) {
            if (!output) cancelled = false;
            if (insert) inputData = data;
            int delta = insert ? moved : -moved;
            if (output) brewed += delta;
            else if (BarrelRule.TANNIN.equals(id)) tannin += delta;
            else if (BarrelRule.WATER.equals(id)) water += delta;
            else {
                otherId = id;
                other += delta;
            }
            if (amount(false) == 0) inputData = null;
            progress = 0;
        }
        return moved;
    }

    void restoreTannin(int input, int output) {
        tannin = water > 0 ? 0 : Math.max(0, Math.min(input, CAPACITY));
        brewed = Math.max(0, Math.min(output, CAPACITY - water - tannin));
    }

    boolean fillTannin(int amount) {
        if (inputData != null || amount <= 0 || other > 0 || water > 0 || amount > freeSpace()) return false;
        tannin += amount;
        cancelled = false;
        progress = 0;
        return true;
    }

    boolean drainTannin(int amount) {
        if (brewed == 0 && inputData != null) return false;
        if (brewed > 0 && !BarrelRule.TANNIN.equals(outputId)) return false;
        if (amount <= 0 || (brewed > 0 ? brewed : tannin) < amount) return false;
        if (brewed > 0) brewed -= amount;
        else { tannin -= amount; cancelled = false; }
        progress = 0;
        return true;
    }


    void restore(int savedWater, int savedProgress) {
        water = Math.max(0, Math.min(CAPACITY, savedWater));
        cancelled = false;
        inputData = null;
        tannin = brewed = other = 0;
        activeRecipe = otherId = "";
        outputId = BarrelRule.TANNIN;
        progress = Math.max(0, savedProgress);
    }

    boolean rain() {
        return !cancelled && PortSettings.active.rainFillsBarrels && progress == 0 && fill(Math.min(PortSettings.active.rainFillAmount, freeSpace()));
    }

    boolean fill(int amount) {
        if (inputData != null || amount <= 0 || other > 0 || tannin > 0 || amount > freeSpace()) return false;
        water += amount;
        cancelled = false;
        progress = 0;
        return true;
    }

    boolean drain(int amount) {
        if (inputData != null || amount <= 0 || amount > water) return false;
        water -= amount;
        cancelled = false;
        progress = 0;
        return true;
    }

    int batches(boolean sealed, BarrelRule rule, int items, int freeOutput) {
        if (rule == null || rule.sealed != sealed || amount(false) == 0 || !rule.accepts(fluid(false))) return 0;
        int batches = Math.min(items / rule.count, amount(false) / rule.fluidCost);
        if (rule.hasItem) batches = Math.min(batches, freeOutput / rule.yield);
        if (rule.produced > 0) {
            if (brewed > 0 && !rule.outputFluid.equals(outputId)) return 0;
            batches = Math.min(batches, (CAPACITY - brewed) / rule.produced);
            int expansion = rule.produced - rule.fluidCost;
            if (expansion > 0) batches = Math.min(batches, freeSpace() / expansion);
        }
        return batches;
    }

    int tick(boolean sealed, BarrelRule rule, int items, int freeOutput) {
        int batches = batches(sealed, rule, items, freeOutput);
        if (batches <= 0) {
            progress = 0;
            return 0;
        }
        if (progress >= rule.ticks) progress = 0;
        if (++progress < rule.ticks) return 0;
        transfer(false, fluid(false), false, batches * rule.fluidCost, true, inputData);
        if (rule.produced > 0) {
            outputId = rule.outputFluid;
            brewed += batches * rule.produced;
        }
        return batches;
    }
}
