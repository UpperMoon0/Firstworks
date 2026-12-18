package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class TextileCraftTest {
    private static final String CLEAN = TextileCraft.CLEAN;
    private static final String RAW = TextileCraft.RAW;
    private static final String CLOTH = TextileCraft.CLOTH;

    private final TextileCraft.Materials<String> items = new TextileCraft.Materials<String>() {
        public boolean empty(String s) { return s.isEmpty(); }
        public String id(String s) { return s.split("/")[0]; }
        public int dye(String s) { return s.startsWith("dye/") ? color(s) : -1; }
        public int color(String s) { return Integer.parseInt(s.split("/")[1]); }
        public boolean planks(String s) { return s.equals("planks"); }
        public String fleece(String id, int count, int color) { return id + "/" + color + "/" + count; }
        public String vanilla(boolean bed, int color) { return (bed ? "bed/" : "wool/") + color; }
    };

    private String craft(TextileCraft kind, String... grid) {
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
                    assertEquals(kind + "/" + color + "/" + n, craft(TextileCraft.DYE, grid));
                }
            }
        }
        assertEquals("", craft(TextileCraft.DYE, RAW, CLEAN, "dye/3", ""));
        assertEquals("", craft(TextileCraft.DYE, RAW, RAW, "dye/3", "dye/4"));
        assertEquals("", craft(TextileCraft.DYE, "dye/3", "", "", ""));
    }

    @Test public void bedsAndWoolRequireMatchingCleanColors() {
        for (int color = 0; color < 16; color++) {
            String wool = CLEAN + "/" + color;
            String other = CLEAN + "/" + (15 - color);
            assertEquals("wool/" + color, craft(TextileCraft.WOOL, wool, wool, wool, wool));
            assertEquals("", craft(TextileCraft.WOOL, wool, wool, other, wool));
            assertEquals("", craft(TextileCraft.WOOL, wool, wool, RAW, wool));
            String[] grid = {CLOTH, CLOTH, CLOTH, wool, wool, wool, "planks", "planks", "planks"};
            assertEquals("bed/" + color, craft(TextileCraft.BED, grid));
            for (int i = 0; i < grid.length; i++) {
                String original = grid[i];
                grid[i] = other;
                assertEquals("", craft(TextileCraft.BED, grid));
                grid[i] = original;
            }
        }
        assertFalse(TextileCraft.BED.fits(2, 2));
    }
}
