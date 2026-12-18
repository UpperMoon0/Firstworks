package com.nstut.firstworks;

/** The loader adapter owns the two actual item stacks, preserving tags and components. */
final class BarrelProcess {
    static final int CAPACITY = 4000;
    int water;
    int tannin;
    int brewed;
    int progress;

    int freeSpace() { return CAPACITY - water - tannin - brewed; }

    int amount(boolean output) { return output ? brewed : water + tannin; }

    int transfer(boolean output, boolean solution, boolean insert, int requested, boolean execute) {
        if (requested <= 0) return 0;
        int amount;
        if (insert) {
            if (output || (solution ? water : tannin) > 0) return 0;
            amount = Math.min(requested, freeSpace());
        } else {
            if (solution != (output || tannin > 0)) return 0;
            amount = Math.min(requested, amount(output));
        }
        if (execute && amount > 0) {
            int delta = insert ? amount : -amount;
            if (output) brewed += delta;
            else if (solution) tannin += delta;
            else water += delta;
            progress = 0;
        }
        return amount;
    }

    void restoreTannin(int input, int output) {
        tannin = water > 0 ? 0 : Math.max(0, Math.min(input, CAPACITY));
        brewed = Math.max(0, Math.min(output, CAPACITY - water - tannin));
    }

    boolean fillTannin(int amount) {
        if (amount <= 0 || water > 0 || amount > freeSpace()) return false;
        tannin += amount;
        progress = 0;
        return true;
    }

    boolean drainTannin(int amount) {
        if (amount <= 0 || (brewed > 0 ? brewed : tannin) < amount) return false;
        if (brewed > 0) brewed -= amount;
        else tannin -= amount;
        progress = 0;
        return true;
    }


    void restore(int savedWater, int savedProgress) {
        water = Math.max(0, Math.min(CAPACITY, savedWater));
        tannin = brewed = 0;
        progress = Math.max(0, savedProgress);
    }

    boolean rain() {
        return PortSettings.active.rainFillsBarrels && progress == 0 && fill(Math.min(PortSettings.active.rainFillAmount, freeSpace()));
    }

    boolean fill(int amount) {
        if (amount <= 0 || tannin > 0 || amount > freeSpace()) return false;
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
    int tick(boolean sealed, BarrelRule rule, int items, int freeOutput) {
        int batches = sealed && rule != null ? rule.batches(items, rule.needsTannin ? tannin : water,
                rule.brewsTannin ? CAPACITY - brewed : freeOutput) : 0;
        if (batches <= 0) {
            progress = 0;
            return 0;
        }
        if (progress >= rule.ticks) progress = 0;
        if (++progress < rule.ticks) return 0;
        if (rule.needsTannin) {
            tannin -= batches * rule.fluidCost;
            progress = 0;
        } else drain(batches * rule.fluidCost);
        if (rule.brewsTannin) brewed += batches * rule.yield;
        return batches;
    }
}
