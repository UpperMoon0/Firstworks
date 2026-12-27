package com.nstut.firstworks;

/** Knife + living log, optional collector, wait for the harvest. */
public final class ResinDisplay {
    private ResinDisplay() {}

    public static final int HEIGHT = 42;
    public static final int DEFAULT_SPEED = 3;

    public interface Translation { String get(String key, Object... args); }

    public static String estimate(boolean cup, int speed, Translation text) {
        if (speed <= 0) return text.get("jei.firstworks.resin.paused");
        // A section samples 'speed' positions per tick out of 16^3, at nominal 20 TPS.
        int steps = cup ? ResinCycle.CAPACITY : ResinCycle.SCAR_STAGES;
        double mean = 4096.0 * ResinCycle.GROWTH_DENOMINATOR * steps / (20.0 * speed);
        if (mean < 1) return text.get("jei.firstworks.resin.instant");
        long seconds = Math.round(mean);
        if (seconds < 60) return text.get("jei.firstworks.resin.seconds", seconds);
        return text.get("jei.firstworks.resin.minutes", seconds / 60, seconds % 60);
    }

    public static void draw(boolean cup, int speed, Translation translation, java.util.function.ToIntFunction<String> width,
                            FoundryDisplay.Text text, RecipeSymbol.Fill pixels) {
        int ink = 0xff777777;
        pixels.rect(34, 15, 43, 17, ink);
        pixels.rect(38, 12, 40, 20, ink);
        FoundryDisplay.arrow(pixels, 71, cup ? 81 : 89, 16);
        if (cup) FoundryDisplay.arrow(pixels, 108, 117, 16);
        int clock = cup ? 121 : 95;
        RecipeSymbol.TIME.draw(pixels, clock, 12);
        String label = estimate(cup, speed, translation);
        int size = width.applyAsInt(label);
        text.draw(label, Math.max(0, Math.min(clock + 4 - size / 2, 166 - size)), 29);
        FoundryDisplay.arrow(pixels, cup ? 133 : 110, 142, 16);
    }
}
