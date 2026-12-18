package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ManualInventoryTest {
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

    private final ManualInventory<Stack> slots = new ManualInventory<Stack>(new Stack("", 0, 0)) {
        int count(Stack stack) { return stack.size; }
        int limit(Stack stack) { return 64; }
        String id(Stack stack) { return stack.item; }
        Stack copy(Stack stack, int size) { return new Stack(stack.item, size, stack.component); }
        boolean same(Stack a, Stack b) { return a.item.equals(b.item) && a.component == b.component; }
        Stack create(String item, int size) { return new Stack(item, size, 0); }
        void consume(Stack stack, int amount) { stack.size -= amount; }
    };
    private final List<Stack> returned = new ArrayList<>();

    private final Stack empty = slots.create("", 0);

    private boolean use(String station, Stack stack, ManualInventory.Action action, long time) {
        return slots.interact(station, stack, false, false, action, time, returned::add);
    }

    @Test public void everyDefaultRecipeConsumesOneBatchAndPaysOnce() {
        assertTrue(ManualData.RECIPES.length == 13 || ManualData.RECIPES.length == 15);
        long start = 0;
        for (ManualRecipe recipe : ManualData.RECIPES) {
            start += 250;
            String station = recipe.station;
            Stack input = slots.create(recipe.ingredient, recipe.required);
            for (int n = 0; n < recipe.required; n++) assertTrue(use(station, input, ManualInventory.Action.NONE, start));
            assertEquals(0, input.size);
            for (int n = 0; n < recipe.crushes; n++) {
                assertFalse(use(station, empty, ManualInventory.Action.GRIND, start + 4 * n));
                assertTrue(use(station, empty, ManualInventory.Action.CRUSH, start + 4 * n));
                assertFalse(use(station, empty, ManualInventory.Action.CRUSH, start + 4 * n + 1));
            }
            int step = station.equals("quern") ? 5 : 1;
            for (int n = 0; n < recipe.work; n += step) {
                assertEquals(0, slots.output.size);
                assertTrue(use(station, empty, ManualInventory.Action.GRIND, start + 100 + n));
                if (recipe.crushes > 0 && n + 1 < recipe.work)
                    assertFalse(use(station, empty, ManualInventory.Action.GRIND, start + 100 + n));
            }
            assertEquals(0, slots.input.size);
            assertEquals(recipe.result, slots.output.item);
            assertEquals(recipe.yieldCount, slots.output.size);
            assertTrue(use(station, empty, ManualInventory.Action.NONE, start + 200));
            assertFalse(use(station, empty, ManualInventory.Action.NONE, start + 201));
            assertEquals(1, returned.size());
            returned.clear();
        }
    }

    @Test public void wheelChangesRecipeAndReturnsExactInputOnCancel() {
        Stack clay = new Stack("firstworks:refractory_clay", 3, 43);
        assertTrue(use("pottery_wheel", clay, ManualInventory.Action.NONE, 0));
        assertTrue(use("pottery_wheel", empty, ManualInventory.Action.NONE, 1));
        assertEquals(1, slots.progress);
        assertFalse(use("pottery_wheel", slots.create(clay.item, 1), ManualInventory.Action.NONE, 2));
        assertTrue(use("pottery_wheel", clay, ManualInventory.Action.NONE, 3));
        assertEquals(0, slots.progress);
        assertTrue(slots.interact("pottery_wheel", empty, false, true, ManualInventory.Action.NONE, 4, returned::add));
        assertEquals(43, returned.get(0).component);
        assertEquals(2, returned.get(0).size);
        assertEquals(1, clay.size);
    }

    @Test public void moldPressesWithHeldStackWithoutChargingExtraClay() {
        Stack clay = slots.create("minecraft:clay_ball", 8);
        for (int n = 0; n < 3; n++) assertTrue(use("brick_mold", clay, ManualInventory.Action.NONE, n));
        assertEquals(7, clay.size);
        assertEquals("firstworks:unfired_clay_brick", slots.output.item);
        assertFalse(use("brick_mold", clay, ManualInventory.Action.NONE, 4));
    }

    @Test public void mortarRequiresTopFaceAndSeparateZones() {
        assertEquals(ManualInventory.Action.NONE, ManualInventory.action(false, .5, .5));
        assertEquals(ManualInventory.Action.CRUSH, ManualInventory.action(true, .55, .45));
        assertEquals(ManualInventory.Action.GRIND, ManualInventory.action(true, .65, .5));
    }

    @Test public void quernAutomationRespectsBatchBoundsFacesAndComponents() {
        StationSlots<Stack> quern = new StationSlots<>(slots, () -> "quern", () -> {});
        Stack wheat = new Stack("minecraft:wheat", 64, 7);
        assertEquals(0, quern.insert(0, wheat, 64, true, false));
        assertEquals(4, quern.insert(0, wheat, 64, false, true));
        assertEquals(0, quern.get(0).size);
        assertEquals(2, quern.insert(0, wheat, 2, false, false));
        assertEquals(0, quern.insert(0, new Stack("minecraft:wheat", 1, 1), 1, false, false));
        assertEquals(2, quern.insert(0, wheat, 64, false, false));
        assertEquals(7, quern.get(0).component);
        assertEquals(0, quern.extract(0, 4, false, false));
        slots.output = new Stack("firstworks:flour", 4, 8);
        assertEquals(0, quern.extract(1, 4, true, false));
        assertEquals(3, quern.extract(1, 3, false, false));
        assertEquals(1, quern.get(1).size);
        assertEquals(8, quern.get(1).component);
    }
}
