package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class CreativeEntriesTest {
    @Test public void allBarkAndFleeceVariantsAppearExactlyOnce() {
        List<String> entries = new ArrayList<>();
        CreativeEntries.appearances("firstworks:tree_bark", entries::add);
        assertEquals(11, entries.size());
        assertEquals(new HashSet<>(Arrays.asList("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
                "mangrove", "cherry", "bamboo", "crimson", "warped")), new HashSet<>(entries));
        for (String item : new String[]{WorkshopCraft.RAW, WorkshopCraft.CLEAN}) {
            entries.clear();
            CreativeEntries.appearances(item, entries::add);
            assertEquals(16, entries.size());
            for (int color = 0; color < 16; color++) assertEquals(Integer.toHexString(color), entries.get(color));
        }
    }

    @Test public void includesScriptedStationsWithoutPullingInOtherItems() {
        assertTrue(CreativeEntries.includes("firstworks:basket", false));
        assertTrue(CreativeEntries.includes("pack:loom", true));
        assertFalse(CreativeEntries.includes("minecraft:barrel", false));
        List<String> entries = new ArrayList<>();
        CreativeEntries.appearances("pack:loom", entries::add);
        assertEquals(Arrays.asList(""), entries);
    }
}
