package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class BarrelInventoryTest {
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
}
