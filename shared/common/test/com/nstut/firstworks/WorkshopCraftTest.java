package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class WorkshopCraftTest {
    private static final String CLEAN = WorkshopCraft.CLEAN;
    private static final String RAW = WorkshopCraft.RAW;
    private static final String CLOTH = WorkshopCraft.CLOTH;

    private final WorkshopCraft.Materials<String> items = new WorkshopCraft.Materials<String>() {
        public boolean empty(String s) { return s.isEmpty(); }
        public String id(String s) { return s.split("/")[0]; }
        public int dye(String s) { return s.startsWith("dye/") ? color(s) : -1; }
        public int color(String s) { return Integer.parseInt(s.split("/")[1]); }
        public boolean wheatFlour(String s) { return s.equals("example:flour") || s.equals("firstworks:flour"); }
        public boolean waterBottle(String s) { return s.equals("water"); }
        public boolean knife(String s) { return s.equals("knife"); }
        public String create(String s) { return s; }
        public boolean planks(String s) { return s.equals("planks"); }
        public String fleece(String id, int count, int color) { return id + "/" + color + "/" + count; }
        public String vanilla(boolean bed, int color) { return (bed ? "bed/" : "wool/") + color; }
    };

    private String craft(WorkshopCraft kind, String... grid) {
        int size = grid.length == 9 ? 3 : 2;
        return kind.craft(size, size, i -> grid[i], items, "");
    }

    @Test public void dyeingAcceptsOneToEightOfSameKindAndAnyOriginalColor() {
        for (int color = 0; color < 16; color++) {
            for (String kind : new String[]{RAW, CLEAN}) {
                for (int n = 1; n <= 8; n++) {
                    String[] grid = new String[9];
                    grid[0] = "dye/" + color;
                    for (int i = 1; i <= 8; i++) grid[i] = i <= n ? kind + "/" + i : "";
                    assertEquals(kind + "/" + color + "/" + n, craft(WorkshopCraft.DYE, grid));
                }
            }
        }
        assertEquals("", craft(WorkshopCraft.DYE, RAW, CLEAN, "dye/3", ""));
        assertEquals("", craft(WorkshopCraft.DYE, RAW, RAW, "dye/3", "dye/4"));
        assertEquals("", craft(WorkshopCraft.DYE, "dye/3", "", "", ""));
    }

    @Test public void textileExamplesTrackEnabledRecipesAndCraftEveryDisplayedColor() {
        assertTrue(TextileDisplay.active(id -> false).isEmpty());
        assertEquals(32, TextileDisplay.active(id -> true).size());
        Set<String> ids = new HashSet<>();
        for (boolean bed : new boolean[]{false, true}) {
            String name = bed ? "textile_bed" : "wool_block";
            List<TextileDisplay> displays = TextileDisplay.active(("firstworks:" + name)::equals);
            assertEquals(16, displays.size());
            for (int color = 0; color < 16; color++) {
                TextileDisplay display = displays.get(color);
                assertEquals(bed, display.bed);
                assertEquals(color, display.color);
                assertEquals(bed ? 3 : 2, display.width());
                String dye = color == 14 ? "red" : Integer.toString(color);
                assertEquals("firstworks:jei/" + name + "_" + dye, display.id(dye));
                assertTrue(ids.add(display.id(dye)));
                List<String> grid = new ArrayList<>();
                display.fill(grid, CLOTH, items.fleece(CLEAN, 1, display.color), "planks");
                assertEquals(display.width() * display.width(), grid.size());
                WorkshopCraft craft = bed ? WorkshopCraft.BED : WorkshopCraft.WOOL;
                assertEquals(items.vanilla(bed, color),
                        craft.craft(display.width(), display.width(), grid::get, items, ""));
            }
        }
    }

    @Test public void bedsAndWoolRequireMatchingCleanColors() {
        for (int color = 0; color < 16; color++) {
            String wool = CLEAN + "/" + color;
            String other = CLEAN + "/" + (15 - color);
            assertEquals("wool/" + color, craft(WorkshopCraft.WOOL, wool, wool, wool, wool));
            assertEquals("", craft(WorkshopCraft.WOOL, wool, wool, other, wool));
            assertEquals("", craft(WorkshopCraft.WOOL, wool, wool, RAW, wool));
            String[] grid = {CLOTH, CLOTH, CLOTH, wool, wool, wool, "planks", "planks", "planks"};
            assertEquals("bed/" + color, craft(WorkshopCraft.BED, grid));
            for (int i = 0; i < grid.length; i++) {
                String original = grid[i];
                grid[i] = other;
                assertEquals("", craft(WorkshopCraft.BED, grid));
                grid[i] = original;
            }
        }
        assertFalse(WorkshopCraft.BED.fits(2, 2));
    }

    @Test public void scrapingAndDoughRejectExtraOrSubstitutedInputs() {
        String flour = "firstworks:flour";
        assertEquals("firstworks:dough", craft(WorkshopCraft.DOUGH, "water", "example:flour", "", ""));
        String hide = "firstworks:soaked_hide";
        assertEquals("firstworks:scraped_hide", craft(WorkshopCraft.SCRAPE, "knife", "", hide, ""));
        assertEquals("", craft(WorkshopCraft.SCRAPE, hide, hide, "knife", ""));
        assertEquals("", craft(WorkshopCraft.SCRAPE, hide, "", "knife", "knife"));
        assertEquals("", craft(WorkshopCraft.SCRAPE, hide, "", "sword", ""));
        assertEquals("firstworks:dough", craft(WorkshopCraft.DOUGH, "water", flour, "", ""));
        assertEquals("", craft(WorkshopCraft.DOUGH, "potion", flour, "", ""));
        assertEquals("", craft(WorkshopCraft.DOUGH, "water", flour, "", flour));
    }
}
