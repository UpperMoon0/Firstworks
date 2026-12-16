package com.nstut.firstworks;

import com.nstut.firstworks.content.workshop.HeatTemperature;
import com.nstut.firstworks.content.workshop.TemperatureUnit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeatTemperatureTest {
    @Test void neverDisplayAThresholdBeforeItIsReached() {
        assertEquals("499.7°C", TemperatureUnit.CELSIUS.format(499.7));
        assertEquals("500°C", TemperatureUnit.CELSIUS.format(500));
        assertEquals("500.3°C", TemperatureUnit.CELSIUS.format(500.3));
        for (var unit : TemperatureUnit.values()) {
            assertNotEquals(unit.format(500), unit.format(Math.nextDown(500.0)));
        }
    }

    @Test void coolingThresholdsRetainRecipePrecisionInEveryUnit() {
        assertEquals("900.09°C", TemperatureUnit.CELSIUS.formatThreshold(900.09));
        assertEquals("900.01°C", TemperatureUnit.CELSIUS.formatThreshold(900.01));
        assertEquals("1652.162°F", TemperatureUnit.FAHRENHEIT.formatThreshold(900.09));
        assertEquals("1652.018°F", TemperatureUnit.FAHRENHEIT.formatThreshold(900.01));
        assertEquals("1173.24K", TemperatureUnit.KELVIN.formatThreshold(900.09));
        assertEquals("1173.16K", TemperatureUnit.KELVIN.formatThreshold(900.01));
        for (var unit : TemperatureUnit.values()) {
            assertEquals(unit.format(900), unit.format(900.09));
            assertNotEquals(unit.formatThreshold(900), unit.formatThreshold(Math.nextUp(900.0)));
        }
    }

    @Test void unitsConvertTheSameTemperature() {
        assertEquals("100°C", TemperatureUnit.CELSIUS.format(100));
        assertEquals("212°F", TemperatureUnit.FAHRENHEIT.format(100));
        assertEquals(373.15, TemperatureUnit.KELVIN.convert(100), 0.0001);
        assertEquals("373.15K", TemperatureUnit.KELVIN.format(100));
        assertEquals("68°F", TemperatureUnit.FAHRENHEIT.format(20));
    }
    @Test void temperaturesRespectItemMaximumAndColdFloor() {
        assertEquals(20, HeatTemperature.celsius(0, 1100), 0.001);
        assertEquals(1100, HeatTemperature.celsius(1, 1100), 0.001);
        assertEquals(1250, HeatTemperature.celsius(1, 1250), 0.001);
        assertEquals(560, HeatTemperature.celsius(0.5F, 1100), 0.001);
        assertEquals(20, HeatTemperature.celsius(-1, 1100), 0.001);
        assertEquals(1100, HeatTemperature.celsius(2, 1100), 0.001);
    }
    @Test void countdownEndsAtForgeThresholdRatherThanCold() {
        assertEquals(45, HeatTemperature.workableSeconds(1200, 1200));
        assertEquals(28, HeatTemperature.workableSeconds(860, 1200));
        assertEquals(0, HeatTemperature.workableSeconds(300, 1200));
        assertEquals(0, HeatTemperature.workableSeconds(200, 1200));
        assertEquals(1, HeatTemperature.workableSeconds(301, 1200));
        assertEquals(0, HeatTemperature.workableSeconds(301, 1201));
    }
    @Test void itemTemperatureOverridesAreValidated() {
        assertTrue(HeatTemperature.validOverride("other_mod:hot_metal=1450"));
        assertTrue(HeatTemperature.validOverride("minecraft:copper_ingot = 1100"));
        for (Object entry : new Object[]{"bad item=1100", "minecraft:copper_ingot=20",
                "minecraft:copper_ingot=5001", "minecraft:copper_ingot=NaN", "minecraft:copper_ingot", 7})
            assertFalse(HeatTemperature.validOverride(entry));
    }
}
