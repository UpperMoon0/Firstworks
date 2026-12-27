package com.nstut.firstworks;

import java.util.function.ToIntFunction;

/** Pixel coordinates for the item, fluid and equipment slots across JEI versions. */
public final class FoundryDisplay {
    private FoundryDisplay() {}

    public static final String[] SMELTING = {"crucible_furnace", "crucible", "bellows", "tuyere"};
    public static final String[] CASTING = {"crucible", "pouring_spout", "casting_channel", "casting_mold"};

    public static int stationX(int count, int index) {
        return 76 + 21 * index - (count - 1) * 21 / 2;
    }

    public static int fluidX(Foundry.Page page) {
        if (page.fluidIn) return page.input == null ? 8 : 36;
        return page.output == null ? 144 : 114;
    }

    public static boolean overMetrics(double y) {
        return y >= 29 && y < 43;
    }

    public interface Text { void draw(String value, int x, int y); }

    private static void arrow(RecipeSymbol.Fill fill, int x, int end) {
        int color = 0xff777777;
        fill.rect(x, 13, end - 4, 16, color);
        for (int i = 0; i < 5; i++) fill.rect(end - i, 14 - i, end - i + 1, 15 + i, color);
    }

    public static void draw(Foundry.Page page, int stations, String temperature, ToIntFunction<String> width,
                            Text text, RecipeSymbol.Fill fill) {
        boolean filling = "fill".equals(page.action);
        boolean emptying = "empty".equals(page.action);
        arrow(fill, filling ? 56 : 30, stationX(stations, 0) - 6);
        arrow(fill, stationX(stations, stations - 1) + 21, emptying ? 108 : 136);
        if (filling || emptying) {
            int x = filling ? 30 : 137;
            fill.rect(x - 3, 14, x + 4, 15, 0xff545454);
            fill.rect(x, 11, x + 1, 18, 0xff545454);
        }
        String value = page.smelting() ? temperature : "";
        if ("cast".equals(page.action)) value = java.math.BigDecimal.valueOf(page.ticks)
                .divide(java.math.BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString() + " s";
        String volume = page.fluid == null ? "" : page.amount + " mB";
        int total = value.isEmpty() ? 0 : 12 + width.applyAsInt(value);
        if (!volume.isEmpty()) total += (total > 0 ? 14 : 0) + 12 + width.applyAsInt(volume);
        int x = (168 - total) / 2;
        if (!value.isEmpty()) {
            RecipeSymbol symbol = page.smelting() ? RecipeSymbol.FLAME : RecipeSymbol.COOL;
            symbol.draw(fill, x, 31);
            text.draw(value, x + 12, 32);
            x += 26 + width.applyAsInt(value);
        }
        if (!volume.isEmpty()) {
            (emptying || "cast".equals(page.action) ? RecipeSymbol.POUR : RecipeSymbol.DROP).draw(fill, x, 31);
            text.draw(volume, x + 12, 32);
        }
    }
}
