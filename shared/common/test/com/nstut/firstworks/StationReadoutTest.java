package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class StationReadoutTest {
    @Test public void resolvesItemsAndFluidsWithoutLeakingMetadata() {
        String[] both = {"jade.firstworks.barrel.making_both", "mod:item", "fluid@mod:liquid"};
        assertArrayEquals(new Object[]{"item mod:item", "fluid mod:liquid"},
                StationReadout.arguments(both, id -> "item " + id, id -> "fluid " + id));
        String[] timer = {"jade.firstworks.charcoal_mound.remaining", "1:01", "0.25"};
        assertEquals(.25F, StationReadout.progress(timer), 0);
        assertArrayEquals(new Object[]{"1:01"}, StationReadout.arguments(timer, id -> "air", id -> "water"));
    }

    @Test public void boundsProgressAndRejectsInvalidRows() {
        String[] row = {"jade.firstworks.loom.stroke", "3", "4"};
        assertEquals(.75F, StationReadout.progress(row), 0);
        row[2] = "2";
        assertEquals(1F, StationReadout.progress(row), 0);
        for (String bad : new String[]{"0", "NaN", "-1", "invalid"}) {
            row[2] = bad;
            assertEquals(-1F, StationReadout.progress(row), 0);
        }
    }
}
