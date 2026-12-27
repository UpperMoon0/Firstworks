package com.nstut.firstworks;

/** The server rechecks the offhand each tick. Adapters supply native item and player operations. */
interface SpindleWork<L, P, S> {
    int USE_TICKS = 10000000;
    String TIP = "tooltip.firstworks.hand_spindle.use";

    ManualRecipe spinning(L level, S input);
    boolean event(P player, ManualRecipe recipe, S input, boolean before);
    void feedback(L level, P player, boolean finished);
    S snapshot(S input, int count);
    void transfer(L level, P player, S input, ManualRecipe recipe, boolean survival);
    default float durationScale() { return 1F; }
    void wear(P player, S tool);

    default boolean begin(L level, P player, S input) {
        ManualRecipe recipe = spinning(level, input);
        return recipe != null && !event(player, recipe, input, true);
    }

    /** Returns true when vanilla should release the active hand. */
    default boolean advance(L level, P player, S tool, S input, int remaining, boolean survival) {
        ManualRecipe recipe = spinning(level, input);
        if (recipe == null) return true;
        int elapsed = USE_TICKS - remaining;
        if (elapsed > 0 && elapsed % 8 == 0) feedback(level, player, false);
        if (elapsed < Math.max(1, Math.round(recipe.work * durationScale()))) return false;
        // Keep the hand occupied until insertion so a breaking tool cannot swallow the output.
        S consumed = snapshot(input, recipe.required);
        transfer(level, player, input, recipe, survival);
        feedback(level, player, true);
        event(player, recipe, consumed, false);
        if (survival) wear(player, tool);
        return true;
    }
}
