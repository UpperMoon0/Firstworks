package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class BarrelInventoryTest {
    @Test public void appearanceChangesInvalidateCachedDisplayEvenWithTheSameId() {
        StationView before = new BarrelView(WorkshopCraft.RAW, "firstworks:tree_bark", 1000, false, "e", "oak");
        StationView after = StationView.restore("barrel", WorkshopCraft.RAW, 1000, 4000, 0, 0, 0,
                "firstworks:tree_bark", "e", "birch");
        assertFalse(before.same(after));
        assertEquals("birch", after.appearance(true));
        assertEquals("e", after.appearance(false));
        assertFalse(after.same(new BarrelView(WorkshopCraft.RAW, "firstworks:tree_bark", 1000, false, "a", "birch")));
        assertEquals("", StationView.EMPTY.appearance(true));
    }

    @Test public void openBarrelShowsBothTanksAndBothItemsAtTheirSurface() {
        assertSame(StationView.EMPTY, BarrelView.snapshot(slots, false));
        slots.input = slots.create("example:input", 1);
        StationView dry = BarrelView.snapshot(slots, false);
        assertEquals(.5F, dry.pose(0).x, 0);
        assertEquals(0, dry.parts(0, 0).length);
        slots.process.fill(2000);
        StationView.Part half = BarrelView.snapshot(slots, false).parts(0, 0)[0];
        assertEquals("barrel_water", half.model);
        assertEquals(7.825F / 16, half.y, .0001F);
        slots.process.brewed = 2000;
        slots.output = slots.create("example:output", 1);
        StationView full = BarrelView.snapshot(slots, false);
        assertEquals("barrel_tannin", full.parts(0, 0)[0].model);
        assertEquals(.85F, full.parts(0, 0)[0].y, .0001F);
        assertEquals(.86F, full.pose(0).y, .0001F);
        assertEquals(.37F, full.pose(0).x, .0001F);
        assertEquals(.63F, full.secondaryPose().x, .0001F);
        assertSame(StationView.EMPTY, BarrelView.snapshot(slots, true));
        slots.input.size = 0;
        StationView single = BarrelView.snapshot(slots, false);
        assertEquals("example:output", single.item);
        assertTrue(single.secondary.isEmpty());
        assertEquals(.5F, single.pose(0).x, 0);
    }

    static final class Stack {
        final String item;
        int size;
        final int component;

        Stack(String item, int size, int component) {
            this.item = item;
            this.size = size;
            this.component = component;
        }
    }

    private final BarrelInventory<Stack> slots = new BarrelInventory<Stack>(new Stack("", 0, 0)) {
        Stack wash(Stack stack, int size) { return new Stack(WorkshopCraft.CLEAN, size, stack.component); }
        int count(Stack stack) { return stack.size; }
        int limit(Stack stack) { return 64; }
        String id(Stack stack) { return stack.item; }
        Stack copy(Stack stack, int size) { return new Stack(stack.item, size, stack.component); }
        boolean same(Stack a, Stack b) { return a.item.equals(b.item) && a.component == b.component; }
        Stack create(String item, int size) { return new Stack(item, size, 0); }
        void consume(Stack stack, int amount) { stack.size -= amount; }
    };
    private final List<Stack> returned = new ArrayList<>();

    @Test public void overlayReportsTankContentsAndCancellationWithoutChangingState() {
        assertTrue(slots.process.fill(2500));
        slots.cancelled = true;
        StationReadout view = new StationReadout();
        view.barrel(slots, true);
        assertArrayEquals(new String[]{"jade.firstworks.barrel.fluid_capacity", "2500", "4000"}, view.lines.get(0));
        assertArrayEquals(new String[]{"jade.firstworks.barrel.input_fluid", "minecraft:water", "2500"}, view.lines.get(1));
        assertArrayEquals(new String[]{"jade.firstworks.barrel.cancelled"}, view.lines.get(2));
        assertEquals(2500, slots.process.water);
        assertTrue(slots.cancelled);
    }

    @Test public void survivalRettingPreservesExcessAndReturnsContainerOnce() {
        Stack bucket = slots.create("minecraft:water_bucket", 1);
        assertTrue(slots.transferBucket(bucket, false, returned::add));
        assertEquals(0, bucket.size);
        assertFalse(slots.transferBucket(bucket, false, returned::add));
        assertEquals("minecraft:bucket", returned.get(0).item);
        Stack fibre = new Stack("firstworks:plant_fibre", 5, 42);
        for (int i = 0; i < 5; i++) assertTrue(slots.insert(fibre, false));
        assertEquals(0, fibre.size);
        for (int i = 0; i < 1200; i++) slots.tick(true);
        assertEquals(750, slots.process.water);
        assertEquals(4, slots.output.size);
        assertEquals("firstworks:retted_fibre", slots.output.item);
        assertTrue(slots.collect(true, returned::add));
        assertEquals(1, returned.get(1).size);
        assertEquals(42, returned.get(1).component);
        assertTrue(slots.collect(false, returned::add));
        assertFalse(slots.collect(false, returned::add));
        assertEquals(3, returned.size());
    }

    @Test public void refusesMixedComponentsAndUnrelatedItems() {
        assertFalse(slots.insert(slots.create("minecraft:stone", 4), false));
        Stack held = new Stack("minecraft:sand", 64, 3);
        assertTrue(slots.insert(held, true));
        assertEquals(64, held.size);
        assertFalse(slots.insert(new Stack("minecraft:sand", 1, 2), false));
        assertFalse(slots.insert(slots.create("firstworks:raw_hide", 1), false));
        for (int i = 1; i < 64; i++) assertTrue(slots.insert(held, false));
        assertFalse(slots.insert(held, false));
        assertEquals(1, held.size);
        assertEquals(64, slots.input.size);
    }

    @Test public void rainClampsAndFailedBucketTransfersDoNotConsume() {
        slots.process.fill(3950);
        assertTrue(slots.process.rain());
        assertFalse(slots.process.rain());
        assertEquals(4000, slots.process.water);
        Stack water = slots.create("minecraft:water_bucket", 1);
        assertFalse(slots.transferBucket(water, false, returned::add));
        assertEquals(1, water.size);
        Stack bucket = slots.create("minecraft:bucket", 5);
        for (int i = 0; i < 4; i++) assertTrue(slots.transferBucket(bucket, false, returned::add));
        assertFalse(slots.transferBucket(bucket, false, returned::add));
        assertEquals(1, bucket.size);
        assertEquals(4, returned.size());
        assertEquals(0, slots.process.water);
    }

    @Test public void clayTransfersNeverReturnMetalBuckets() {
        Stack full = slots.create("firstworks:water_clay_bucket", 1);
        assertTrue(slots.transferBucket(full, false, returned::add));
        assertEquals(1000, slots.process.water);
        assertEquals("firstworks:clay_bucket", returned.get(0).item);
        assertTrue(slots.transferBucket(returned.get(0), false, returned::add));
        assertEquals("firstworks:water_clay_bucket", returned.get(1).item);
        assertEquals(0, slots.process.water);
        assertEquals(0, returned.get(0).size);
        assertEquals(0, full.size);
    }

    @Test public void uncollectedOutputBlocksFurtherConsumption() {
        slots.input = slots.create("minecraft:rotten_flesh", 16);
        slots.process.fill(1000);
        for (int i = 0; i < 6000; i++) slots.tick(true);
        slots.process.fill(1000);
        for (int i = 0; i < 6000; i++) slots.tick(true);
        assertEquals(8, slots.input.size);
        assertEquals(1000, slots.process.water);
        assertEquals(1, slots.output.size);
    }

    @Test public void washingRetainsFleeceColorAndLimitsBatchesByWater() {
        Stack red = new Stack(WorkshopCraft.RAW, 3, 14);
        assertTrue(slots.process.fill(500));
        for (int i = 0; i < 3; i++) assertTrue(slots.insert(red, false));
        assertFalse(slots.insert(new Stack(WorkshopCraft.RAW, 1, 11), false));
        for (int i = 0; i < 599; i++) slots.tick(true);
        assertEquals(0, slots.output.size);
        slots.tick(true);
        assertEquals(WorkshopCraft.CLEAN, slots.output.item);
        assertEquals(2, slots.output.size);
        assertEquals(14, slots.output.component);
        assertEquals(1, slots.input.size);
        assertEquals(0, slots.process.water);
    }

    @Test public void brewedTanninDrainsBeforeWaterAndMustBeReturnedAsInput() {
        assertTrue(slots.process.fill(4000));
        Stack bark = new Stack("firstworks:tree_bark", 8, 1);
        while (bark.size > 0) assertTrue(slots.insert(bark, false));
        for (int i = 0; i < 5999; i++) slots.tick(true);
        assertEquals(0, slots.process.brewed);
        slots.tick(true);
        assertEquals(2000, slots.process.brewed);
        assertEquals(2000, slots.process.water);
        assertEquals(0, slots.process.freeSpace());
        assertFalse(slots.process.fill(1));
        Stack hides = slots.create("firstworks:scraped_hide", 4);
        while (hides.size > 0) assertTrue(slots.insert(hides, false));
        slots.tick(true);
        assertEquals(0, slots.process.progress);
        assertTrue(slots.transferBucket(slots.create("firstworks:clay_bucket", 1), false, returned::add));
        assertEquals("firstworks:tannin_clay_bucket", returned.get(0).item);
        assertFalse(slots.transferBucket(returned.get(0), false, returned::add));
        assertEquals(1, returned.get(0).size);
        Stack buckets = slots.create("minecraft:bucket", 3);
        for (int i = 0; i < 3; i++) assertTrue(slots.transferBucket(buckets, false, returned::add));
        assertEquals("firstworks:tannin_solution_bucket", returned.get(1).item);
        assertEquals("minecraft:water_bucket", returned.get(2).item);
        assertTrue(slots.transferBucket(returned.get(0), false, returned::add));
        assertEquals("firstworks:clay_bucket", returned.get(4).item);
        assertFalse(slots.process.rain());
        for (int i = 0; i < 11999; i++) slots.tick(true);
        assertEquals(0, slots.output.size);
        slots.tick(true);
        assertEquals("firstworks:tannin_soaked_hide", slots.output.item);
        assertEquals(4, slots.output.size);
        assertEquals(0, slots.process.tannin);
        assertEquals(4000, slots.process.freeSpace());
    }

    @Test public void heavyLeatherUsesTwoLeatherAndHalfABucket() {
        assertTrue(slots.process.fillTannin(1000));
        Stack leather = slots.create("minecraft:leather", 5);
        while (leather.size > 0) assertTrue(slots.insert(leather, false));
        for (int i = 0; i < 12000; i++) slots.tick(true);
        assertEquals(1, slots.input.size);
        assertEquals(2, slots.output.size);
        assertEquals("firstworks:heavy_leather", slots.output.item);
        assertEquals(0, slots.process.tannin);
    }

    @Test public void restoreClampsCombinedVolumeAndRejectsMixedInputs() {
        slots.process.restore(1500, 0);
        slots.process.restoreTannin(4000, Integer.MAX_VALUE);
        assertEquals(0, slots.process.tannin);
        assertEquals(2500, slots.process.brewed);
        assertEquals(0, slots.process.freeSpace());
    }
}
