package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class FibreHarvestTest {
    @Test public void handUsesStrictChanceBoundary() {
        assertTrue(FibreHarvest.succeeds(false, () -> 0.0));
        assertTrue(FibreHarvest.succeeds(false, () -> Math.nextDown(0.30)));
        assertFalse(FibreHarvest.succeeds(false, () -> 0.30));
        assertFalse(FibreHarvest.succeeds(false, () -> Math.nextDown(1.0)));
    }

    @Test public void knifeDoesNotAdvanceWorldRandom() {
        assertTrue(FibreHarvest.succeeds(true, () -> { throw new AssertionError("Unexpected roll"); }));
    }
}
