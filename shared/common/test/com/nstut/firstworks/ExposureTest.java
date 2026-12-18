package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class ExposureTest {
    @Test public void cauldronRequiresLiquidContactInsideWalls() {
        assertTrue(Exposure.submerged(.5, .5625, .5, .8125, 1));
        assertFalse(Exposure.submerged(.5, .563, .5, .813, 1));
        assertFalse(Exposure.submerged(.5, .4, .5, .65, 0));
        assertFalse(Exposure.submerged(.125, .4, .5, .65, 3));
        assertFalse(Exposure.submerged(.5, 0, .5, .25, 3));
    }

    @Test public void boundedAirAndQuenchingStopAtAmbient() {
        assertEquals(2, Exposure.multiplier(false, -1), 0);
        assertEquals(.5, Exposure.multiplier(false, 2), 0);
        assertEquals(1, Exposure.multiplier(false, Double.NaN), 0);
        assertEquals(497, Exposure.cool(500, Exposure.multiplier(true, -1), 1100), 0);
        assertEquals(20, Exposure.cool(21, 10, 1100), 0);
    }
}
