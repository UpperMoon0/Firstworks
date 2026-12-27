package com.nstut.firstworks;

import java.util.Properties;
import org.junit.Test;
import static org.junit.Assert.*;

public class PortSettingsTest {
    @Test public void optionalFeaturesDefaultOnAndCanBeDisabledIndependently() {
        Properties values = new Properties();
        PortSettings defaults = new PortSettings(values);
        assertTrue(defaults.enableBarkDrops && defaults.enablePlantFibreDrops
                && defaults.enableResinScarring && defaults.enableAirAutomation);
        values.setProperty("enableBarkDrops", "false");
        PortSettings bark = new PortSettings(values);
        assertFalse(bark.enableBarkDrops);
        assertTrue(bark.enablePlantFibreDrops && bark.enableResinScarring && bark.enableAirAutomation);
        values.setProperty("enablePlantFibreDrops", "false");
        values.setProperty("enableResinScarring", "false");
        values.setProperty("enableAirAutomation", "false");
        values.setProperty("bellowsFoodCost", "0");
        PortSettings off = new PortSettings(values);
        assertFalse(off.enablePlantFibreDrops || off.enableResinScarring || off.enableAirAutomation);
        assertEquals(0, off.bellowsFoodCost);
    }

    @Test public void mortarThresholdDefaultAndBoundaries() {
        Properties values = new Properties();
        assertEquals(6, new PortSettings(values).mortarTapTicks);
        for (int ticks : new int[]{1, 10, 20}) {
            values.setProperty("mortarTapTicks", Integer.toString(ticks));
            assertEquals(ticks, new PortSettings(values).mortarTapTicks);
        }
    }

    @Test public void gatesKeepWinningRecipesAndOnlyDisableMatchingRoutes() {
        Properties p = new Properties();
        p.setProperty("bindPrimitiveVanillaTools", "false");
        p.setProperty("enableMasonryProgression", "false");
        p.setProperty("enableGrainProgression", "false");
        PortSettings settings = new PortSettings(p);
        assertFalse(settings.changeVanilla("wooden_axe"));
        assertTrue(settings.changeVanilla("iron_axe"));
        assertFalse(settings.changeVanilla("bread"));
        for (String id : Progression.MASONRY.vanilla) assertFalse(id, settings.changeVanilla(id));
        for (String id : Progression.MASONRY.bound) assertTrue(id, settings.disabledRecipe(id));
        assertFalse(settings.disabledRecipe("mortar_bound_custom"));
        assertTrue(settings.disabledRecipe("mortar_bound_brick_block"));
        assertFalse(settings.disabledRecipe("wash_raw_fleece"));
        p.setProperty("enableTextileProgression", "false");
        p.setProperty("bindVanillaToolRecipes", "false");
        p.setProperty("enablePrimitiveCopperProgression", "false");
        settings = new PortSettings(p);
        assertTrue(settings.disabledRecipe("wash_raw_fleece"));
        assertFalse(settings.disabledRecipe("mix_mortar"));
        assertFalse(settings.changeVanilla("white_bed"));
        assertFalse(settings.changeVanilla("iron_axe"));
        assertFalse(settings.changeVanilla("copper_ingot_from_smelting_raw_copper"));
        assertFalse(settings.changeVanilla("furnace"));
    }

    @Test public void overridesAffectBothMaximumAndCoolingRate() {
        Properties p = new Properties();
        PortSettings defaults = new PortSettings(p);
        assertEquals(1250, defaults.maximum("minecraft:iron_ingot"));
        assertEquals(1100, defaults.maximum(HeatData.INGOT));
        p.setProperty("itemMaxHeatCelsius", "test:metal=100,test:metal=2000");
        PortSettings custom = new PortSettings(p);
        assertEquals(1000, custom.maximum("minecraft:iron_ingot"));
        assertEquals(1010, HeatInventory.cooled(2500, 0, 1800, custom.maximum("test:metal")), .001);
        assertEquals(20, HeatInventory.cooled(Double.NaN, 0, 0, 1000), 0);
    }

    @Test public void invalidValuesCannotDisableSafeguards() {
        for (String entry : new String[]{"rainFillAmount=0", "charcoalMinLogs=65", "charcoalMaxLogs=257",
                "rainFillsBarrels=maybe", "stationCoolingRate=NaN", "plantFibreHandChance=Infinity",
                "quernManualWorkPerCrank=1.5", "mortarTapTicks=0", "mortarTapTicks=21", "bellowsFoodCost=21", "airUseHigh=0"}) {
            String[] pair = entry.split("=");
            Properties p = new Properties();
            p.setProperty(pair[0], pair[1]);
            try {
                new PortSettings(p);
                fail(entry);
            } catch (IllegalArgumentException expected) {
                assertNotNull(expected.getMessage());
            }
        }
    }

    @Test public void overridesChangeHarvestAndRainWithoutOverflow() {
        PortSettings original = PortSettings.active;
        try {
            Properties p = new Properties();
            p.setProperty("plantFibreHandChance", "0");
            p.setProperty("crucibleBaseTemperature", "1300");
            p.setProperty("rainFillAmount", "3500");
            PortSettings.active = new PortSettings(p);
            assertEquals(1300, PortSettings.active.crucibleBoostTemperature);
            assertFalse(FibreHarvest.succeeds(false, () -> 0));
            assertTrue(FibreHarvest.succeeds(true, () -> 0));
            BarrelProcess barrel = new BarrelProcess();
            assertTrue(barrel.rain());
            assertEquals(3500, barrel.water);
            assertTrue(barrel.rain());
            assertEquals(4000, barrel.water);
            p.setProperty("rainFillsBarrels", "false");
            PortSettings.active = new PortSettings(p);
            assertFalse(new BarrelProcess().rain());
        } finally {
            PortSettings.active = original;
        }
    }
}
