package com.nstut.firstworks;

/** Stored cup levels are 0..8. A dry cut has an empty cup and needs a fresh incision. */
public final class ResinCycle {
    public static final int SCAR_STAGES = 3;
    public static final int GROWTH_DENOMINATOR = 3;
    public static final int CAPACITY = 8;
    public static final int DRY = CAPACITY + 1;

    public static int amount(int level) {
        return level == DRY ? 0 : level;
    }

    // A full harvest always needs a fresh cut. Smaller harvests can also dry out.
    public static int afterHarvest(int level, int roll) {
        return roll < level ? DRY : 0;
    }

    private ResinCycle() {}
}
