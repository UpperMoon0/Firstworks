package com.nstut.firstworks;

import java.io.StringReader;
import org.junit.Test;
import static org.junit.Assert.*;

public class FluidContactTest {
    @Test public void onlyOccupiedPartOfFluidBlockQuenchesTheItem() {
        assertTrue(Exposure.insideFluid(.2, .25));
        assertFalse(Exposure.insideFluid(.25, .25));
        assertFalse(Exposure.insideFluid(.2, -.25));
        assertTrue(Exposure.insideFluid(.75, -.25));
        assertFalse(Exposure.insideFluid(0, 0));
    }

    @Test public void taggedWaterUsesHighestPriorityProfileAndExcludesLava() {
        CoolingProfiles profiles = new CoolingProfiles();
        profiles.read("pack:brine", () -> new StringReader(
                "{'medium':'pack:brine','multiplier':3,'priority':2}"));
        profiles.read("pack:ordinary", () -> new StringReader(
                "{'medium':'minecraft:water','multiplier':4,'priority':1}"));
        assertEquals("pack:brine", profiles.fluid(false, true, tag -> true).id);
        assertEquals("pack:ordinary", profiles.fluid(false, true, CoolingProfiles.WATER::equals).id);
        assertEquals(CoolingProfiles.AIR, profiles.fluid(true, true, tag -> true).medium);
    }
}
