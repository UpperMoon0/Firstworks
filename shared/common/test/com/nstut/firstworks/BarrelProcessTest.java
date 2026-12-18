package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class BarrelProcessTest {
    private final WaterRecipe fibre = WaterRecipe.find("firstworks:plant_fibre");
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
        assertNull(WaterRecipe.find("minecraft:dirt"));
        WaterRecipe sand = WaterRecipe.find("minecraft:sand");
        assertEquals(16, sand.batches(64, 4000, 64));
        assertEquals(4, sand.yield);
        assertEquals("firstworks:mortar", sand.result);
        WaterRecipe rot = WaterRecipe.find("minecraft:rotten_flesh");
        assertEquals(6000, rot.ticks);
        assertEquals(1, rot.batches(8, 1000, 64));
        assertEquals(0, rot.batches(7, 1000, 64));
        WaterRecipe soak = WaterRecipe.find(rot.result);
        assertEquals("firstworks:soaked_hide", soak.result);
        assertEquals(2400, soak.ticks);
        assertEquals(4, soak.batches(4, 1000, 64));
    }
}
