package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class HeatReadoutTest {
    @Test public void convertAfterRoundingDownSoThresholdsNeverAppearEarly() {
        assertEquals("499.9\u00b0C", HeatReadout.Unit.CELSIUS.format(499.999));
        assertEquals("931.82\u00b0F", HeatReadout.Unit.FAHRENHEIT.format(499.999));
        assertEquals("773.05K", HeatReadout.Unit.KELVIN.format(499.999));
        assertEquals("932\u00b0F", HeatReadout.Unit.FAHRENHEIT.format(500));
    }

    @Test public void endpointAndMaterialControlCountdownAndState() {
        ManualRecipe recipe = new ManualRecipe("stone_anvil", HeatData.INGOT, 1, "test:part", 1, 0, 1);
        recipe.heatTicks = 3600;
        recipe.minimum = 500;
        assertEquals("warm", new HeatReadout(HeatData.INGOT, recipe, 499.999, .3, 20).state);
        HeatReadout ready = new HeatReadout(HeatData.INGOT, recipe, 560, .3, 20);
        assertEquals("workable", ready.state);
        assertEquals(10, ready.seconds);
        assertEquals(0, new HeatReadout(HeatData.INGOT, recipe, 500, .3, 20).seconds);
        assertEquals(-1, new HeatReadout(HeatData.INGOT, recipe, 560, .3, 500).seconds);
        assertEquals("annealing", new HeatReadout("firstworks:cast_copper_billet", null, 560, .3, 20).state);
        assertEquals("cold", new HeatReadout(HeatData.INGOT, recipe, 20, .3, 20).state);
    }
}
