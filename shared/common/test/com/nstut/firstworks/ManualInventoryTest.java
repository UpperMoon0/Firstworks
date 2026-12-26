package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ManualInventoryTest {
    @Test public void quernShowsBatchBeforeWorkThenPickup() {
        StationReadout view = new StationReadout();
        slots.input = slots.create("minecraft:egg", 1);
        view.manual(slots, "quern", 0);
        assertArrayEquals(new String[]{"jade.firstworks.quern.loaded", "1", "4"}, view.lines.get(0));
        assertEquals(0.25f, StationReadout.progress(view.lines.get(0)), 0);
        slots.input = slots.create("minecraft:egg", 4);
        slots.progress = 5;
        view.lines.clear();
        view.manual(slots, "quern", 1);
        assertEquals("firstworks:crushed_eggshells", StationReadout.icon(view.lines.get(0)));
        assertEquals(0.2f, StationReadout.progress(view.lines.get(1)), 0.001f);
        slots.output = slots.create("firstworks:crushed_eggshells", 2);
        view.lines.clear();
        view.manual(slots, "quern", 2);
        assertEquals(1, view.lines.size());
        assertArrayEquals(new String[]{"jade.firstworks.workshop.collect", "2", "firstworks:crushed_eggshells"}, view.lines.get(0));
    }

    @Test public void potteryWarnsAboutTheNextPickupBeforeOfferingCollection() {
        StationReadout view = new StationReadout();
        slots.input = slots.create("example:clay", 1);
        slots.catalyst = slots.create("example:hot", 1);
        view.pottery(slots, false, false, false, null, stack -> stack == slots.catalyst ? 900 : 20);
        assertEquals("jade.firstworks.workshop.collect_next", view.lines.get(0)[0]);
        assertEquals("example:hot", view.lines.get(0)[1]);
        assertEquals("jade.firstworks.heat_protection", view.lines.get(1)[0]);
        slots.output = slots.create("example:fired", 1);
        view.lines.clear();
        view.pottery(slots, true, true, true, null, stack -> 900);
        view.manual(slots, "pottery_wheel", 1);
        assertEquals("jade.firstworks.workshop.item_temperature", view.lines.get(0)[0]);
        assertEquals("example:fired", view.lines.get(0)[1]);
        assertEquals("heat.firstworks.locked", view.lines.get(1)[0]);
        assertEquals("jade.firstworks.workshop.protected", view.lines.get(2)[0]);
        assertEquals("jade.firstworks.workshop.collect", view.lines.get(3)[0]);
    }

    @Test public void potteryRefusedCollectionKeepsBatchAndProgress() {
        Stack result = new Stack("example:result", 3, 1);
        Stack mold = new Stack("example:mold", 1, 2);
        slots.input = new Stack("example:input", 2, 3);
        slots.output = result;
        slots.catalyst = mold;
        slots.progress = 5;
        List<Stack> attempts = new ArrayList<>();
        assertFalse(slots.interactChecked("pottery_wheel", slots.empty, false, true, ManualInventory.Action.NONE,
                1, stack -> { attempts.add(stack); return false; }));
        assertSame(result, attempts.get(0));
        assertSame(result, slots.output);
        assertEquals(5, slots.progress);
        assertTrue(slots.interactChecked("pottery_wheel", slots.empty, false, false, ManualInventory.Action.NONE,
                2, attempts::add));
        assertSame(slots.empty, slots.output);
        assertFalse(slots.interactChecked("pottery_wheel", slots.empty, false, true, ManualInventory.Action.NONE,
                3, stack -> { attempts.add(stack); return false; }));
        assertSame(mold, attempts.get(2));
        assertSame(mold, slots.catalyst);
        assertEquals(2, slots.input.size);
    }

    @Test public void potterySinglePayloadCollectionPreservesUncollectedOutputAndFailedTransfer() {
        Stack result = new Stack("example:hot", 3, 7);
        slots.output = result;
        slots.catalyst = new Stack("example:mold", 1, 2);
        assertTrue(slots.interactAmountChecked("pottery_wheel", slots.empty, false, false,
                ManualInventory.Action.NONE, 1, source -> 1));
        assertSame(result, slots.output);
        assertEquals(2, result.size);
        assertEquals(7, result.component);
        assertFalse(slots.interactAmountChecked("pottery_wheel", slots.empty, false, false,
                ManualInventory.Action.NONE, 2, source -> 0));
        assertSame(result, slots.output);
        assertEquals(2, result.size);
        assertTrue(slots.interactAmountChecked("pottery_wheel", slots.empty, false, false,
                ManualInventory.Action.NONE, 3, source -> 2));
        assertSame(slots.empty, slots.output);
        assertEquals(1, slots.catalyst.size);
    }

    @Test public void carriedWheelInsertionIsWholeAndDoesNotShapeRejectedInput() {
        override = new ManualRecipe("pottery_wheel", "example:input", 2, "example:output", 1, 0, 3);
        Stack offered = new Stack("example:input", 2, 7);
        slots.output = new Stack("example:result", 1, 0);
        assertFalse(slots.insertCarriedWheel(offered));
        assertEquals(2, offered.size);
        slots.output = slots.empty;
        assertTrue(slots.insertCarriedWheel(offered));
        assertEquals(0, offered.size);
        assertEquals(2, slots.input.size);
        assertEquals(7, slots.input.component);
        Stack bad = new Stack("example:wrong", 1, 0);
        assertFalse(slots.insertCarriedWheel(bad));
        assertEquals(1, bad.size);
        assertEquals(0, slots.progress);
    }

    @Test public void wheelTreatsOutputAndDropsWithoutChangingOtherManualStations() {
        StationSlots<Stack> wheel = new StationSlots<>(slots, () -> "pottery_wheel", () -> {},
                (source, limit) -> new Stack(source.item, source.size, 7));
        slots.output = new Stack("example:pottery", 2, 0);
        assertEquals(7, wheel.preview(3).component);
        assertEquals(0, slots.output.component);
        assertEquals(1, wheel.extract(3, 1, false, false));
        assertEquals(7, slots.output.component);
        assertEquals(1, slots.output.size);
        Stack material = new Stack("example:clay", 1, 0);
        assertEquals(7, wheel.drop(material, "pottery_wheel").component);
        assertSame(material, wheel.drop(material, "brick_mold"));
    }

    @Test public void spindleCyclesEightActiveFramesWithoutIdle() {
        float[] frames = {1F, .125F, .25F, .375F, .5F, .625F, .75F, .875F};
        for (int tick = 0; tick < 24; tick++) assertEquals(frames[tick % 8], SpindleFrame.property(tick), 0F);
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

    private final java.util.List<StationCue> cues = new java.util.ArrayList<>();
    private ManualRecipe override;
    private boolean veto;
    private int attemptsToStart;
    private final ManualInventory<Stack> slots = new ManualInventory<Stack>(new Stack("", 0, 0)) {
        @Override boolean acceptsCatalyst(String item) {
            return override != null && item.equals(override.catalyst);
        }
        @Override ManualRecipe select(String station, String item, int count) {
            if (override != null && override.ingredient.equals(item) && count >= override.required) return override;
            return super.select(station, item, count);
        }
        @Override void cue(StationCue cue) { cues.add(cue); }
        @Override boolean event(String name, boolean start, String id, Stack input, Stack output, Stack catalyst) {
            if (start) attemptsToStart++;
            return start && veto;
        }
        int count(Stack stack) { return stack.size; }
        int limit(Stack stack) { return stack.item.equals("minecraft:egg") ? 16 : 64; }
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

    @Test public void manualRetriesRespectStationSpecificVetoRules() {
        String[] stations = {"pottery_wheel", "brick_mold", "quern"};
        String[] items = {"firstworks:refractory_clay", "minecraft:clay_ball", "minecraft:brick"};
        for (int i = 0; i < stations.length; i++) {
            slots.input = slots.create(items[i], 1);
            slots.progress = 0;
            attemptsToStart = 0;
            veto = true;
            use(stations[i], empty, ManualInventory.Action.NONE, 1);
            assertEquals(1, attemptsToStart);
            assertEquals(0, slots.progress);
            assertEquals(1, slots.input.size);
            assertEquals(i == 0, slots.cancelled);
            veto = false;
            assertTrue(use(stations[i], empty, ManualInventory.Action.NONE, 2));
            assertEquals(2, attemptsToStart);
            assertTrue(slots.progress > 0);
            assertFalse(slots.cancelled);
        }
    }

    @Test public void mortarVetoPersistsUntilTheBatchChanges() {
        String station = "mortar_and_pestle";
        slots.input = slots.create("minecraft:bone", 1);
        veto = true;
        assertTrue(use(station, empty, ManualInventory.Action.CRUSH, 1));
        assertTrue(slots.cancelled);
        veto = false;
        assertFalse(use(station, empty, ManualInventory.Action.CRUSH, 6));
        assertEquals(1, attemptsToStart);
        assertTrue(slots.interact(station, empty, false, true, ManualInventory.Action.NONE, 7, returned::add));
        assertFalse(slots.cancelled);
        assertTrue(use(station, returned.get(0), ManualInventory.Action.NONE, 8));
        assertTrue(use(station, empty, ManualInventory.Action.CRUSH, 9));
        assertEquals(2, attemptsToStart);
    }

    @Test public void wheelCapacityAndCoolingUseTheActualBatch() {
        String wheel = "pottery_wheel";
        Stack clay = slots.create("example:clay", 3);
        override = new ManualRecipe(wheel, clay.item, 1, "example:small", 1, 0, 3);
        override.recipeId = "example:small";
        assertTrue(slots.interact(wheel, clay, false, true, ManualInventory.Action.LOAD_THREE, 0, returned::add));
        assertEquals(3, slots.input.size);
        slots.progress = 2;
        slots.coolWheel(stack -> stack == slots.input ? slots.create("example:cooled", 3) : stack);
        assertEquals(0, slots.progress);
        slots.input = empty;
        StationSlots<Stack> automation = new StationSlots<>(slots, () -> wheel, () -> {});
        assertEquals(3, automation.insert(0, slots.create("example:clay", 3), 3, false, false));
        slots.input = empty;
        override.catalyst = "example:clay";
        Stack dual = slots.create("example:clay", 2);
        assertTrue(use(wheel, dual, ManualInventory.Action.NONE, 1));
        assertTrue(use(wheel, dual, ManualInventory.Action.NONE, 2));
        assertEquals(1, slots.input.size);
        assertEquals(1, slots.catalyst.size);
    }

    @Test public void mortarReloadDoesNotInheritProgressOrVeto() {
        String mortar = "mortar_and_pestle";
        slots.input = slots.create("example:clay", 1);
        override = new ManualRecipe(mortar, slots.input.item, 1, "example:small", 2, 2, 3);
        override.recipeId = "example:replacement";
        slots.activeRecipe = "example:old";
        slots.progress = 2;
        slots.cancelled = true;
        assertTrue(use(mortar, empty, ManualInventory.Action.CRUSH, 10));
        assertEquals(1, attemptsToStart);
        assertEquals(1, slots.progress);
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
        assertEquals(java.util.Arrays.asList(StationCue.BATCH_ONE, StationCue.BATCH_TWO, StationCue.BATCH_THREE), cues);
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

    @Test public void everyBundledMortarInputHasAQuernRecipeWithAtLeastEqualYield() {
        for (ManualRecipe mortar : ManualData.RECIPES) {
            if (!mortar.station.equals("mortar_and_pestle")) continue;
            assertTrue(mortar.ingredient, java.util.Arrays.stream(ManualData.RECIPES).anyMatch(q ->
                    q.station.equals("quern") && q.ingredient.equals(mortar.ingredient)
                    && q.result.equals(mortar.result)
                    && q.yieldCount * mortar.required >= mortar.yieldCount * q.required));
        }
    }

    @Test public void everyDefaultRecipeConsumesOneBatchAndPaysOnce() {
        assertTrue(ManualData.RECIPES.length == 16 || ManualData.RECIPES.length == 20);
        long start = 0;
        for (ManualRecipe recipe : ManualData.RECIPES) {
            cues.clear();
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
            if (station.equals("mortar_and_pestle")) {
                assertEquals(recipe.crushes, java.util.Collections.frequency(cues, StationCue.CRUSH));
                assertEquals((recipe.work + 9) / 10, java.util.Collections.frequency(cues, StationCue.GRIND));
                assertEquals(StationCue.MORTAR_TAKE, cues.get(cues.size() - 1));
            } else if (station.equals("quern")) {
                assertEquals((recipe.work + 4) / 5, java.util.Collections.frequency(cues, StationCue.CRANK));
                assertEquals(StationCue.QUERN_DONE, cues.get(cues.size() - 1));
            } else if (station.equals("brick_mold")) {
                assertEquals(recipe.work, java.util.Collections.frequency(cues, StationCue.PRESS));
                assertEquals(StationCue.MOLD_TAKE, cues.get(cues.size() - 1));
            } else if (station.equals("pottery_wheel")) {
                assertEquals(recipe.work, java.util.Collections.frequency(cues, StationCue.SHAPE));
                assertEquals(StationCue.COMPLETE, cues.get(cues.size() - 1));
            }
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
        Stack different = slots.create(clay.item, 1);
        assertTrue(use("pottery_wheel", different, ManualInventory.Action.NONE, 2));
        assertEquals(1, different.size); // Failed insertion falls through to wheel work.
        assertEquals(2, slots.progress);
        assertEquals(43, slots.input.component);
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
        assertTrue(use("brick_mold", clay, ManualInventory.Action.NONE, 4));
        assertEquals(7, clay.size);
        assertEquals(0, slots.input.size);
        assertEquals(0, slots.output.size);
        assertEquals(1, returned.size());
        assertEquals("firstworks:unfired_clay_brick", returned.get(0).item);
        assertFalse(use("brick_mold", empty, ManualInventory.Action.NONE, 5));
        override = new ManualRecipe("brick_mold", clay.item, 2, "example:brick", 1, 0, 1);
        assertFalse(new ManualRecipe("brick_mold", clay.item, 3, "example:other", 1, 0, 1).preferredTo(override));
        assertTrue(use("brick_mold", clay, ManualInventory.Action.NONE, 6));
        assertFalse(use("brick_mold", empty, ManualInventory.Action.NONE, 7));
        assertTrue(use("brick_mold", clay, ManualInventory.Action.NONE, 8));
        assertEquals(2, slots.input.size);
        assertTrue(use("brick_mold", empty, ManualInventory.Action.NONE, 9));
        assertEquals("example:brick", slots.output.item);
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
        override = new ManualRecipe("quern", wheat.item, 8, "example:meal", 1, 0, 1);
        override.priority = 10;
        assertFalse(use("quern", empty, ManualInventory.Action.NONE, 1));
        assertEquals(0, slots.rotationSteps);
        assertEquals(4, quern.get(0).size);
        override = null;
        assertEquals(0, quern.extract(0, 4, false, false));
        slots.output = new Stack("firstworks:flour", 4, 8);
        assertEquals(0, quern.extract(1, 4, true, false));
        assertEquals(3, quern.extract(1, 3, false, false));
        assertEquals(1, quern.get(1).size);
        assertEquals(8, quern.get(1).component);
        slots.input = slots.create("minecraft:egg", 1);
        override = new ManualRecipe("quern", "minecraft:egg", 17, "example:meal", 1, 0, 1);
        assertSame(override, slots.offered("quern", slots.input));
        assertEquals(17, slots.inputLimit("quern", slots.input));
        assertNull(slots.readyRecipe("quern"));
        slots.output = empty;
        Stack eggs = slots.create("minecraft:egg", 16);
        assertEquals(15, quern.insert(0, eggs, 15, false, false));
        assertNull(slots.readyRecipe("quern"));
        assertEquals(1, quern.insert(0, eggs, 16, false, true));
        assertTrue(use("quern", eggs, ManualInventory.Action.NONE, 2));
        assertEquals(17, slots.input.size);
        assertSame(override, slots.readyRecipe("quern"));
        assertTrue(use("quern", empty, ManualInventory.Action.NONE, 3));
        assertEquals("example:meal", slots.output.item);
    }

    @Test public void jadeMortarFollowsActualStageWorkAndPausesWhenReleased() {
        String mortar = "mortar_and_pestle";
        StationReadout view = new StationReadout();
        slots.input = slots.create("minecraft:egg", 1);
        view.manual(slots, mortar, 0);
        assertArrayEquals(new String[]{"hint.firstworks.input_count", "1", "4"}, view.lines.get(0));
        slots.input = slots.create("minecraft:egg", 4);
        override = new ManualRecipe(mortar, "minecraft:egg", 8, "example:powder", 1, 0, 1);
        assertEquals(8, slots.inputLimit(mortar, slots.input));
        assertEquals("hint.firstworks.mortar.crush", slots.mortarHint(ManualInventory.Action.CRUSH, (key, args) -> key));
        view.lines.clear();
        view.manual(slots, mortar, 0);
        assertEquals("jade.firstworks.mortar.making", view.lines.get(0)[0]);
        assertArrayEquals(new String[]{"hint.firstworks.mortar.stage", "1", "2", "action.firstworks.crush", "0", "1"},
                view.lines.get(1));
        assertTrue(use(mortar, empty, ManualInventory.Action.CRUSH, 1));
        Stack extra = slots.create("minecraft:egg", 1);
        assertFalse(use(mortar, extra, ManualInventory.Action.NONE, 2));
        assertEquals(1, extra.size);
        assertEquals(4, slots.input.size);
        assertEquals(1, slots.progress);
        assertTrue(use(mortar, empty, ManualInventory.Action.GRIND, 2));
        assertEquals(1, attemptsToStart);
        view.lines.clear();
        view.manual(slots, mortar, 3);
        assertArrayEquals(new String[]{"hint.firstworks.mortar.stage", "2", "2", "action.firstworks.grind", "1", "16"},
                view.lines.get(1));
        assertEquals("hint.firstworks.mortar.grind", view.lines.get(2)[0]);
        assertEquals("hint.firstworks.mortar.active", view.lines.get(3)[0]);
        view.lines.clear();
        view.manual(slots, mortar, 4);
        assertEquals("hint.firstworks.mortar.paused", view.lines.get(3)[0]);
    }
}
