package com.nstut.firstworks;

/** Knife + living log, optional collector, wait for the harvest. */
public final class ResinDisplay {
    private ResinDisplay() {}

    public static void draw(boolean cup, RecipeSymbol.Fill pixels) {
        int ink = 0xff777777;
        pixels.rect(34, 15, 43, 17, ink);
        pixels.rect(38, 12, 40, 20, ink);
        FoundryDisplay.arrow(pixels, 71, cup ? 81 : 89, 16);
        if (cup) FoundryDisplay.arrow(pixels, 108, 117, 16);
        RecipeSymbol.TIME.draw(pixels, cup ? 121 : 95, 12);
        FoundryDisplay.arrow(pixels, cup ? 133 : 110, 142, 16);
    }
}
