package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ManualInventoryTest {
    @Test public void spindleUsesTwoTicksPerFrame() {
        float[] frames = {0, .34F, .67F, 1F};
        for (int tick = 0; tick < 24; tick++) assertEquals(frames[tick / 2 % 4], SpindleFrame.property(tick), 0F);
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

    @Test public void wheelRingsChooseBatchOnlyOnAnEmptyWheel() {
        String wheel = "pottery_wheel";
        Stack clay = new Stack("firstworks:refractory_clay", 8, 42);
        int expected = 0;
        for (double x : new double[]{.5, .75, .91}) {
            ManualInventory.Action hit = ManualInventory.action(wheel, true, x, .5);
            assertTrue(slots.interact(wheel, clay, false, true, hit, 0, returned::add));
            assertEquals(++expected, slots.input.size);
            assertEquals(42, slots.input.component);
            slots.input = empty;
        }
        assertEquals(2, clay.size);
        ManualInventory.Action rim = ManualInventory.action(wheel, true, .5, .1);
        assertTrue(slots.interact(wheel, clay, false, true, rim, 0, returned::add));
        assertEquals(1, slots.input.size);
        assertTrue(slots.interact(wheel, clay, true, true, rim, 0, returned::add));
        assertEquals(2, slots.input.size);
        assertEquals(1, clay.size);
        slots.input = empty;
        assertTrue(slots.interact(wheel, clay, true, true, rim, 0, returned::add));
        assertEquals(3, slots.input.size);
        assertEquals(1, clay.size);
        assertEquals(ManualInventory.Action.NONE, ManualInventory.action(wheel, false, .5, .1));
        assertEquals(ManualInventory.Action.GRIND, ManualInventory.action("mortar_and_pestle", true, .5, .1));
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

    @Test public void stationPartsReactToWorkAndFacing() {
        StationView crush = new StationView("mortar_and_pestle", "stone", 1, 6, 0, 2);
        StationView.Part lift = crush.part(crush.station, 90, 2.5F);
        assertEquals(.67F, lift.y, .001);
        assertEquals(0, lift.tilt, .001);
        assertEquals(90, lift.rotation, .001);
        StationView grind = new StationView(crush.station, "stone", 4, 6, 0, 2);
        StationView.Part stroke = grind.part(grind.station, 0, 2.5F);
        assertEquals(.055, Math.hypot(stroke.x - .5F, stroke.z - .5F), .001);
        assertEquals(27 + 6 * Math.sin(2.5 * .72), stroke.tilt, .001);
        assertEquals(.055, Math.hypot(grind.part(grind.station, 0, 0).x - .5F,
                grind.part(grind.station, 0, 0).z - .5F), .001);
        assertEquals(.5, grind.part(grind.station, 0, 7).x, .001);
        assertEquals(27, grind.part(grind.station, 0, 7).tilt, .001);
        assertEquals("quern_runner", grind.part("quern", 0, 0).model);
        assertNull(grind.part("brick_mold", 0, 0));
    }

    @Test public void quernInterpolatesByWorkAndKeepsRotationAcrossCollection() {
        QuernMotion motion = new QuernMotion();
        motion.update(0, 1, 100, false);
        motion.update(1, 1, 100, true);
        assertEquals(14.625, motion.rotation(101, .5F), .001);
        assertEquals(14.625, motion.rotation(101, .5F), .001);
        assertEquals(45, motion.rotation(105, 0), .001);
        motion.update(9, 8, 105, true);
        assertEquals(279, motion.rotation(106, 1), .001);
        assertEquals(45, motion.rotation(150, 0), .001);
        slots.rotationSteps = 9;
        StationView view = StationView.manual("quern", slots);
        assertEquals(45, view.part("quern", 90, 0).rotation, .001);
        assertEquals(0, view.pose(0).rotation, .001);
    }

    @Test public void wheelShowsRecipeOutputAndInterpolatesOneTurnStep() {
        assertSame(StationView.EMPTY, StationView.manual("pottery_wheel", slots));
        Stack clay = new Stack("firstworks:refractory_clay", 3, 43);
        assertTrue(use("pottery_wheel", clay, ManualInventory.Action.NONE, 0));
        StationView initial = StationView.manual("pottery_wheel", slots);
        assertEquals(slots.active("pottery_wheel", clay.item, 1).result, initial.item);
        assertTrue(use("pottery_wheel", empty, ManualInventory.Action.NONE, 1));
        StationView working = StationView.manual("pottery_wheel", slots);
        assertFalse(working.same(initial));
        assertEquals(0, working.pose(0).rotation, .001);
        assertEquals(54, working.pose(2.5F).rotation, .001);
        assertEquals(72, working.pose(100).rotation, .001);
        slots.output = slots.create("example:finished", 1);
        StationView done = StationView.manual("pottery_wheel", slots);
        assertEquals("example:finished", done.item);
        assertTrue(done.pose(5).height > initial.pose(5).height);
    }

    @Test public void pressingAndForgingHaveBoundedImpactAndSettle() {
        StationView mold = new StationView("brick_mold", "minecraft:clay_ball", 1, 2, 0);
        assertTrue(mold.pose(2.5F).y < mold.pose(0).y);
        assertEquals(mold.pose(0).y, mold.pose(6).y, .001);
        StationView anvil = new StationView("stone_anvil", "minecraft:iron_ingot", 3, 4, 15);
        assertTrue(anvil.pose(2.5F).depth < anvil.pose(0).depth);
        assertEquals(anvil.pose(0).depth, anvil.pose(6).depth, .001);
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
