package com.nstut.firstworks;

import java.util.function.IntFunction;

/** A slot represents one consumed item regardless of the stack size in the grid. */
enum WorkshopCraft {
    DYE("fleece_dyeing"), WOOL("wool_block"), BED("textile_bed"),
    SCRAPE("scraping"), DOUGH("bottled_water_dough");

    static final String RAW = "firstworks:raw_fleece";
    static final String CLEAN = "firstworks:clean_wool";
    static final String CLOTH = "firstworks:cloth";
    final String id;

    WorkshopCraft(String id) { this.id = id; }

    String recipeId() {
        if (this == SCRAPE) return "scraped_hide";
        return this == DOUGH ? "dough_from_water_bottle" : id;
    }

    boolean fits(int width, int height) {
        return this == BED ? width == 3 && height == 3 : width * height >= (this == WOOL ? 4 : 2);
    }

    interface Materials<S> {
        boolean empty(S stack);
        String id(S stack);
        int dye(S stack);
        int color(S stack);
        boolean planks(S stack);
        boolean waterBottle(S stack);
        default boolean wheatFlour(S stack) { return "firstworks:flour".equals(id(stack)); }
        boolean knife(S stack);
        S create(String id);
        S fleece(String item, int amount, int color);
        S vanilla(boolean bed, int color);
    }

    <S> S craft(int width, int height, IntFunction<S> at, Materials<S> items, S empty) {
        if (!fits(width, height)) return empty;
        if (this == SCRAPE || this == DOUGH) {
            boolean base = false;
            boolean tool = false;
            for (int i = 0; i < width * height; i++) {
                S stack = at.apply(i);
                if (items.empty(stack)) continue;
                if (!base && (this == SCRAPE ? "firstworks:soaked_hide".equals(items.id(stack))
                        : items.wheatFlour(stack))) base = true;
                else if (!tool && (this == SCRAPE ? items.knife(stack) : items.waterBottle(stack))) tool = true;
                else return empty;
            }
            if (!base || !tool) return empty;
            return items.create(this == SCRAPE ? "firstworks:scraped_hide" : "firstworks:dough");
        }
        int color = -1;
        int count = 0;
        String fleece = null;
        for (int slot = 0; slot < width * height; slot++) {
            S stack = at.apply(slot);
            if (items.empty(stack)) {
                if (this == BED) return empty;
                continue;
            }
            String id = items.id(stack);
            if (this == BED && slot < 3) {
                if (!CLOTH.equals(id)) return empty;
            } else if (this == BED && slot >= 6) {
                if (!items.planks(stack)) return empty;
            } else if (this == DYE) {
                if (RAW.equals(id) || CLEAN.equals(id)) {
                    if (fleece != null && !fleece.equals(id)) return empty;
                    fleece = id;
                    count++;
                } else {
                    if (color >= 0) return empty;
                    color = items.dye(stack);
                    if (color < 0) return empty;
                }
            } else {
                if (!CLEAN.equals(id)) return empty;
                int found = items.color(stack);
                if (color != -1 && found != color) return empty;
                color = found;
                count++;
            }
        }
        if (color < 0 || color > 15) return empty;
        if (this == DYE) return count > 0 && count <= 8 ? items.fleece(fleece, count, color) : empty;
        return count == (this == BED ? 3 : 4) ? items.vanilla(this == BED, color) : empty;
    }
}
