package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class BarrelProcessTest {
    private final BarrelRule fibre = BarrelRule.find("firstworks:plant_fibre");
    private final BarrelProcess barrel = new BarrelProcess();

    @Test public void fourFibreRequireExactly1200SealedTicks() {
        assertTrue(barrel.fill(250));
        for (int i = 0; i < 1199; i++) assertEquals(0, barrel.tick(true, fibre, 4, 64));
        assertEquals(250, barrel.water);
        assertEquals(1, barrel.tick(true, fibre, 4, 64));
        assertEquals(4, fibre.count);
        assertEquals("firstworks:retted_fibre", fibre.result);
        assertEquals(4, fibre.yield);
        assertEquals(0, barrel.water);
        assertEquals(0, barrel.tick(true, fibre, 4, 64));
    }

    @Test public void openingResetsWorkAndOccupiedOutputStopsIt() {
        barrel.fill(1000);
        barrel.tick(true, fibre, 16, 64);
        assertEquals(1, barrel.progress);
        barrel.tick(false, fibre, 16, 64);
        assertEquals(0, barrel.progress);
        for (int i = 0; i < 1201; i++) assertEquals(0, barrel.tick(true, fibre, 16, 0));
        assertEquals(1000, barrel.water);
        assertEquals(0, barrel.progress);
    }

    @Test public void restartPreservesPartialBatchAndRemainder() {
        barrel.fill(1000);
        for (int i = 0; i < 1199; i++) barrel.tick(true, fibre, 15, 64);
        BarrelProcess restored = new BarrelProcess();
        restored.restore(barrel.water, barrel.progress);
        assertEquals(3, restored.tick(true, fibre, 15, 64));
        assertEquals(250, restored.water);
        assertEquals(0, restored.progress);
        assertEquals(0, restored.tick(true, fibre, 3, 64));
    }

    @Test public void waterAndStackBoundsAreAtomic() {
        assertTrue(barrel.fill(4000));
        assertFalse(barrel.fill(1));
        assertFalse(barrel.drain(4001));
        assertFalse(barrel.fill(-1));
        assertFalse(barrel.drain(0));
        assertEquals(4000, barrel.water);
        assertEquals(16, fibre.batches(64, 4000, 64));
        assertEquals(0, fibre.batches(4, 249, 64));
        assertEquals(0, fibre.batches(3, 250, 64));
        assertEquals(0, fibre.batches(4, 250, 3));
        assertEquals(1, fibre.batches(8, 250, 64));
    }

    @Test public void mortarAndHidesUseReferenceQuantities() {
        assertNull(BarrelRule.find("minecraft:dirt"));
        BarrelRule sand = BarrelRule.find("minecraft:sand");
        assertEquals(16, sand.batches(64, 4000, 64));
        assertEquals(4, sand.yield);
        assertEquals("firstworks:mortar", sand.result);
        BarrelRule rot = BarrelRule.find("minecraft:rotten_flesh");
        assertEquals(6000, rot.ticks);
        assertEquals(1, rot.batches(8, 1000, 64));
        assertEquals(0, rot.batches(7, 1000, 64));
        BarrelRule soak = BarrelRule.find(rot.result);
        assertEquals("firstworks:soaked_hide", soak.result);
        assertEquals(2400, soak.ticks);
        assertEquals(4, soak.batches(4, 1000, 64));
    }

    @Test public void annotatedWaterRejectsMixingAndKeepsResidualData() {
        assertEquals(500, barrel.transfer(false, BarrelRule.WATER, true, 500, true, "batch"));
        assertFalse(barrel.fill(1));
        assertFalse(barrel.drain(1));
        assertEquals(0, barrel.transfer(false, BarrelRule.WATER, true, 1, true, "other"));
        assertEquals(0, barrel.transfer(false, BarrelRule.WATER, false, 1, true));
        for (int i = 0; i < 1200; i++) barrel.tick(true, fibre, 4, 64);
        assertEquals(250, barrel.water);
        assertEquals("batch", barrel.inputData);
        assertEquals(250, barrel.transfer(false, BarrelRule.WATER, false, 250, true, "batch"));
        assertNull(barrel.inputData);
        assertTrue(barrel.fill(1));
    }

    @Test public void surfaceSyncDistinguishesFluidsAtConstantVolume() {
        BarrelView water = new BarrelView("", "", 500, false);
        StationView lava = StationView.restore("barrel", "", 500, 4000, 0, 0, 0, "", "", "", "minecraft:lava");
        assertEquals("minecraft:lava", ((BarrelView) lava).fluid);
        assertFalse(water.same(lava));
        assertTrue(lava.same(lava));
        BarrelView tagged = new BarrelView("", "", 500, false, "", "", "minecraft:lava", 500, "custom");
        assertFalse(lava.same(tagged));
        assertFalse(tagged.same(new BarrelView("", "", 500, false, "", "", "minecraft:lava", 250, "custom")));
    }
}
