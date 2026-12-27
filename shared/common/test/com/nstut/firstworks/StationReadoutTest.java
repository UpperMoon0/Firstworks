package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class StationReadoutTest {
    @Test public void visualRowsUseRawUnitsAndKeepTimersSeparateFromRegistryIds() {
        assertEquals(0.25f, StationReadout.progress(new String[]{"jade.firstworks.kiln.temperature", "temp@250", "temp@1000"}), 0);
        assertEquals(0.5f, StationReadout.progress(new String[]{"hint.firstworks.mortar.stage", "1", "3", "grind", "2", "4"}), 0);
        assertEquals(1f, StationReadout.progress(new String[]{"jade.firstworks.loom.loading", "5", "4"}), 0);
        assertEquals(-1f, StationReadout.progress(new String[]{"jade.firstworks.barrel.fluid_capacity", "1", "0"}), 0);
        assertEquals("", StationReadout.icon(new String[]{"jade.firstworks.charcoal_mound.seal.remaining", "1:01", "0.25"}));
        assertEquals("minecraft:bucket", StationReadout.icon(new String[]{"jade.firstworks.barrel.input_fluid", "mod:water", "10"}));
        assertEquals("mod:bar", StationReadout.icon(new String[]{"jade.firstworks.workshop.collect", "3", "mod:bar"}));
        assertEquals("firstworks:primitive_tongs", StationReadout.icon(new String[]{"jade.firstworks.heat_protection"}));
    }

    @Test public void jadeOptionsSeparateSharedBlockClassesAndGroupWorkshopMachines() {
        java.util.Set<String> options = new java.util.HashSet<>();
        for (JadeSection section : JadeSection.values()) assertTrue(options.add(section.path));
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("barrel_progress", "loom_progress",
                "brick_mold_progress", "mortar_progress", "quern_progress", "workshop_progress",
                "bellows_air", "charcoal_pile", "charcoal_mound")), options);
        assertEquals(JadeSection.BRICK_MOLD_PROGRESS, JadeSection.manual("brick_mold"));
        assertEquals(JadeSection.MORTAR_PROGRESS, JadeSection.manual("mortar_and_pestle"));
        assertEquals(JadeSection.QUERN_PROGRESS, JadeSection.manual("quern"));
        assertEquals(JadeSection.WORKSHOP_PROGRESS, JadeSection.manual("pottery_wheel"));
        for (HeatInventory.Station station : HeatInventory.Station.values())
            assertEquals(JadeSection.WORKSHOP_PROGRESS, JadeSection.heat(station));
        assertEquals(JadeSection.BELLOWS_AIR, JadeSection.heat(null));
    }

    @Test public void resolvesItemsAndFluidsWithoutLeakingMetadata() {
        String[] both = {"jade.firstworks.barrel.making_both", "mod:item", "fluid@mod:liquid"};
        assertArrayEquals(new Object[]{"item mod:item", "fluid mod:liquid"},
                StationReadout.arguments(both, id -> "item " + id, id -> "fluid " + id));
        String[] timer = {"jade.firstworks.charcoal_mound.seal.remaining", "1:01", "0.25"};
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
