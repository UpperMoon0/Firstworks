package com.nstut.firstworks;

/** The loader adapter owns the two actual item stacks, preserving tags and components. */
final class BarrelProcess {
    static final int CAPACITY = 4000;
    int water;
    int progress;

    void restore(int savedWater, int savedProgress) {
        water = Math.max(0, Math.min(CAPACITY, savedWater));
        progress = Math.max(0, savedProgress);
    }

    boolean rain() {
        return progress == 0 && fill(Math.min(100, CAPACITY - water));
    }

    boolean fill(int amount) {
        if (amount <= 0 || amount > CAPACITY - water) return false;
        water += amount;
        progress = 0;
        return true;
    }

    boolean drain(int amount) {
        if (amount <= 0 || amount > water) return false;
        water -= amount;
        progress = 0;
        return true;
    }

    /** Returns the number of batches committed on this tick. Blocked output pauses all work. */
    int tick(boolean sealed, WaterRecipe rule, int items, int freeOutput) {
        int batches = sealed && rule != null ? rule.batches(items, water, freeOutput) : 0;
        if (batches <= 0) {
            progress = 0;
            return 0;
        }
        if (progress >= rule.ticks) progress = 0;
        if (++progress < rule.ticks) return 0;
        drain(batches * rule.water);
        return batches;
    }
}
