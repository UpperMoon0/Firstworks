package com.nstut.firstworks;

import java.util.function.ToIntFunction;

/** Pixel coordinates for the item, fluid and equipment slots across JEI versions. */
public final class FoundryDisplay {
    private FoundryDisplay() {}

    public static final String[] SMELTING = {"crucible_furnace", "crucible", "bellows"};
    public static final String[] CASTING = {"crucible", "pouring_spout", "casting_channel", "casting_mold"};

    public static int stationX(Foundry.Page page, int count, int index) {
        return page.compression() ? 32 : stationX(count, index);
    }

    public static int stationX(int count, int index) {
        return 76 + 21 * index - (count - 1) * 21 / 2;
    }

    public static int fluidX(Foundry.Page page) {
        if (page.compression()) return 120;
        if (page.fluidIn) return page.input == null ? 8 : 36;
        return page.output == null ? 144 : 114;
    }

    public static int slotY(Foundry.Page page) {
        return page.smelting() || page.compression() || page.airHeating() || "cast".equals(page.action) ? 6 : 15;
    }

    public static boolean showHint(Foundry.Page page, double x, double y) {
        if (slotY(page) == 6) return y >= 29 && y < 43;
        return y >= 17 && y < 30 && (x >= 55 && x < 70 || x >= 97 && x < 109);
    }

    public interface Text { void draw(String value, int x, int y); }

    static void arrow(RecipeSymbol.Fill fill, int x, int end, int y) {
        int color = 0xff777777;
        fill.rect(x, y - 1, end - 4, y + 2, color);
        for (int i = 0; i < 5; i++) fill.rect(end - i, y - i, end - i + 1, y + 1 + i, color);
    }

    public static void draw(Foundry.Page page, int stations, String temperature, ToIntFunction<String> width,
                            Text text, RecipeSymbol.Fill fill) {
        boolean filling = "fill".equals(page.action);
        boolean emptying = "empty".equals(page.action);
        int y = slotY(page) + 8;
        if (page.compression()) {
            arrow(fill, 56, 112, y);
            text.draw(temperature, (168 - width.applyAsInt(temperature)) / 2, 31);
            return;
        }
        if ("blast_air".equals(page.action)) {
            arrow(fill, 30, stationX(stations, 0) - 6, y);
            arrow(fill, stationX(stations, stations - 1) + 21, 136, y);
            RecipeSymbol.FLAME.draw(fill, 147, y - 4);
            String rate = page.amount + " mB/s";
            String duration = "~" + (page.ticks / 20) + " s";
            int x = (168 - 44 - width.applyAsInt(rate) - width.applyAsInt(temperature) - width.applyAsInt(duration)) / 2;
            RecipeSymbol.WIND.draw(fill, x, 31);
            text.draw(rate, x + 11, 32);
            x += width.applyAsInt(rate) + 16;
            RecipeSymbol.HEAT.draw(fill, x, 31);
            text.draw(temperature, x + 11, 32);
            x += width.applyAsInt(temperature) + 16;
            RecipeSymbol.TIME.draw(fill, x, 31);
            text.draw(duration, x + 11, 32);
            return;
        }
        arrow(fill, filling ? 56 : 30, stationX(stations, 0) - 6, y);
        arrow(fill, stationX(stations, stations - 1) + 21, emptying ? 108 : 136, y);
        if (filling || emptying) {
            int x = filling ? 30 : 137;
            fill.rect(x - 3, y, x + 4, y + 1, 0xff545454);
            fill.rect(x, y - 3, x + 1, y + 4, 0xff545454);
            return;
        }
        String value = page.smelting() ? temperature : "";
        if ("cast".equals(page.action)) value = java.math.BigDecimal.valueOf(page.ticks)
                .divide(java.math.BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString() + " s";
        int x = (168 - 12 - width.applyAsInt(value)) / 2;
        (page.smelting() ? RecipeSymbol.FLAME : RecipeSymbol.COOL).draw(fill, x, 31);
        text.draw(value, x + 12, 32);
    }
}
