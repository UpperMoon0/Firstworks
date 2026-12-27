package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class LoomInventoryTest {
    @Test public void gripInterceptsOnlyShuttleHitsAndStaysCapturedAcrossOtherBlocks() {
        Object world = new Object();
        LoomGrip<String> grip = new LoomGrip<>();
        List<String> releases = new ArrayList<>();
        assertNull(grip.update(world, true, "frame", pos -> true, "shuttle"::equals, releases::add));
        assertEquals("shuttle", grip.update(world, true, "shuttle", pos -> true, "shuttle"::equals, releases::add));
        assertEquals("shuttle", grip.update(world, true, "chest", pos -> true, pos -> false, releases::add));
        assertEquals("shuttle", grip.update(world, true, null, pos -> true, pos -> false, releases::add));
        assertTrue(releases.isEmpty());
        assertNull(grip.update(world, false, null, pos -> true, pos -> true, releases::add));
        assertEquals(java.util.Collections.singletonList("shuttle"), releases);
        assertEquals("loom", grip.update(world, true, "loom", pos -> true, pos -> true, releases::add));
        assertNull(grip.update(world, true, "behind", pos -> false, pos -> false, releases::add));
        assertEquals("loom", releases.get(1));
        grip.update(world, true, "old", pos -> true, pos -> true, releases::add);
        assertNull(grip.update(new Object(), true, null, pos -> true, pos -> true, releases::add));
        assertEquals(2, releases.size());
    }

    @Test public void loomVetoClearsOnlyOnCommittedInputChanges() {
        slots.input = slots.create("minecraft:string", LoomData.COST);
        slots.cancelled = true;
        StationSlots<Stack> loom = new StationSlots<>(slots, () -> "loom", () -> {});
        Stack thread = slots.create("minecraft:string", 1);
        Runnable undo = loom.snapshot();
        assertEquals(1, loom.insert(0, thread, 1, false, true));
        assertTrue(slots.cancelled);
        assertEquals(1, loom.insert(0, thread, 1, false, false));
        assertFalse(slots.cancelled);
        undo.run();
        assertTrue(slots.cancelled);
        assertTrue(slots.insert(thread, false));
        assertFalse(slots.cancelled);
    }

    @Test public void gripRequiresAnActiveUncancelledBatchEvenWhenOutputIsPresent() {
        slots.output = slots.create("firstworks:cloth", 1);
        assertFalse(((LoomView) LoomView.snapshot(slots)).canGrab());
        slots.input = slots.create("minecraft:string", LoomData.COST - 1);
        assertFalse(((LoomView) LoomView.snapshot(slots)).canGrab());
        slots.input.size++;
        LoomView active = (LoomView) LoomView.snapshot(slots);
        assertTrue(active.canGrab());
        assertTrue(((LoomView) StationView.restore("loom", "", active.step, active.total, 0,
                active.grindingStart, active.features, active.secondary)).canGrab());
        slots.cancelled = true;
        LoomView cancelled = (LoomView) LoomView.snapshot(slots);
        assertFalse(cancelled.canGrab());
        assertFalse(active.same(cancelled));
    }

    @Test public void gripFollowsDisplayAndServerWithoutFillingTheOpenTrack() {
        assertNull(LoomShape.grip(0, slots, StationView.EMPTY));
        slots.input = slots.create("minecraft:string", LoomData.COST);
        slots.shuttle = .25F;
        StationView display = LoomView.snapshot(slots);
        for (int turns = 0; turns < 4; turns++) {
            double[] grip = LoomShape.grip(turns, slots, StationView.EMPTY);
            assertArrayEquals(grip, LoomShape.grip(turns, slots, display), .0001);
            int axis = 2 * (turns % 2);
            assertEquals(7, grip[axis + 3] - grip[axis], .0001);
            assertEquals(8.1, grip[1], .0001);
            assertEquals(9.9, grip[4], .0001);
            for (double[] box : LoomShape.frame(turns))
                assertFalse(box[0] < 8 && box[3] > 8 && box[1] < 9 && box[4] > 9 && box[2] < 8 && box[5] > 8);
        }
        slots.shuttle = 1;
        assertTrue(LoomShape.grip(0, slots, StationView.EMPTY)[0] > 7);
        assertTrue(LoomShape.grip(0, slots, display)[0] < 3);
        slots.output = slots.create("firstworks:cloth", 1);
        slots.input = slots.create("minecraft:string", 0);
        assertNotNull(LoomShape.grip(0, slots, StationView.EMPTY));
    }

    @Test public void loomReadoutIncludesDirectionEvenBeforeFirstStrokeAndWithPendingOutput() {
        slots.input = slots.create("minecraft:string", LoomData.COST - 1);
        StationReadout view = new StationReadout();
        view.loom(slots);
        assertEquals("jade.firstworks.loom.loading", view.lines.get(0)[0]);
        slots.input.size++;
        view.lines.clear();
        view.loom(slots);
        assertEquals("jade.firstworks.loom.guide_left", view.lines.get(0)[0]);
        assertEquals("jade.firstworks.loom.weaving", view.lines.get(1)[0]);
        assertEquals("jade.firstworks.loom.stroke", view.lines.get(2)[0]);
        slots.output = slots.create("firstworks:cloth", 1);
        slots.passes = 1;
        view.lines.clear();
        view.loom(slots);
        assertEquals("jade.firstworks.workshop.collect", view.lines.get(0)[0]);
        assertEquals("jade.firstworks.loom.guide_right", view.lines.get(1)[0]);
    }

    @Test public void shuttleAndWeftInterpolateTogetherAndHighlightOnlyOnTarget() {
        LoomView loom = new LoomView(1, 4, 12, 2048 << 3, "firstworks:cloth");
        loom.transition(new LoomView(1, 4, 12, 3072 << 3, "firstworks:cloth"));
        StationView.Part[] parts = loom.render(0, .5F, true);
        assertEquals(6, parts.length);
        assertEquals(.05F, parts[4].offsetX, .0001F);
        assertEquals(parts[4].offsetX, parts[5].offsetX, 0);
        assertEquals(.15F, parts[2].scaleX, .0001F);
        assertEquals("loom_shuttle", parts[4].model);
        for (int i = 0; i < 6; i++) assertEquals(i == 2 || i == 5, parts[i].highlighted);
        for (StationView.Part part : loom.render(0, 1, false)) assertFalse(part.highlighted);
        assertTrue(loom.targets(0, .5, .55, .3));
        assertTrue(loom.targets(180, .5, .55, .7));
        assertTrue(loom.targets(-90, .7, .55, .5));
        assertTrue(loom.targets(90, .3, .55, .5));
        assertFalse(loom.targets(0, .8, .55, .3));
        assertFalse(loom.targets(0, .5, .7, .3));
        assertFalse(loom.targets(0, .5, .55, .5));
    }

    @Test public void repeatedSyncPreservesMotionButPackingAndReloadDoNotReplayIt() {
        LoomView start = new LoomView(0, 4, 12, 3584 << 3, "firstworks:cloth");
        LoomView end = new LoomView(0, 4, 12, (4096 << 3) | 6, "firstworks:cloth");
        end.transition(start);
        LoomView repeat = new LoomView(0, 4, 12, end.grindingStart, "firstworks:cloth");
        assertEquals(.2F, repeat.render(0, 0, false)[3].offsetX, .0001F);
        repeat.transition(end);
        assertEquals(.175F, repeat.render(0, .5F, false)[3].offsetX, .0001F);
        LoomView packing = new LoomView(0, 4, 12, (4096 << 3) | 5, "firstworks:cloth");
        packing.transition(repeat);
        assertEquals(.2F, packing.render(0, 0, false)[3].offsetX, .0001F);
    }

    @Test public void beaterMovesOnePixelTowardOperatorAtMidStroke() {
        LoomView loom = new LoomView(0, 4, 12, (4096 << 3) | 6, "firstworks:cloth");
        assertEquals(.5F, loom.render(0, 0, false)[2].z, 0);
        assertEquals(.4375F, loom.render(0, 3, false)[2].z, .0001F);
        assertEquals(.5625F, loom.render(-90, 3, false)[2].x, .0001F);
        assertEquals(.5F, loom.render(0, 6, false)[2].z, .0001F);
    }

    @Test public void warpFillShedAndPackingFollowWork() {
        assertSame(StationView.EMPTY, LoomView.snapshot(slots));
        slots.input = slots.create("minecraft:string", 1);
        StationView partial = LoomView.snapshot(slots);
        assertEquals("warp_a_" + (int) Math.ceil(12D / LoomData.COST), partial.parts(0, 0)[0].model);
        slots.input.size = LoomData.COST;
        slots.passes = 1;
        slots.shuttle = .5F;
        StationView moving = LoomView.snapshot(slots);
        assertEquals("firstworks:cloth", moving.secondary);
        assertTrue(moving.same(StationView.restore("loom", "", moving.step, moving.total, 0,
                moving.grindingStart, moving.features, moving.secondary)));
        assertFalse(moving.same(StationView.restore("loom", "", moving.step, moving.total, 0,
                moving.grindingStart, moving.features, "example:blue_fabric")));
        StationView.Part[] parts = moving.parts(90, 0);
        assertEquals("warp_b_12", parts[0].model);
        assertEquals(1F / LoomData.PASSES, parts[1].scaleY, .001F);
        assertEquals(.20F, parts[2].scaleX, .001F);
        assertEquals(.10F, parts[2].offsetX, .001F);
        slots.shuttle = 0;
        slots.packing = 6;
        StationView packing = LoomView.snapshot(slots);
        assertFalse(packing.same(moving));
        assertEquals(9F / 16, packing.parts(0, 0)[2].y, .001F);
        assertEquals((6.75F + 4.75F * 2 / LoomData.PASSES) / 16, packing.parts(0, 6)[2].y, .001F);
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

    private ManualRecipe custom;

    @Test public void previewSmallestThenPreferLargestAffordableLoomBatch() {
        ManualRecipe small = new ManualRecipe("loom", "example:thread", 4, "example:cloth", 1, 0, 4);
        ManualRecipe large = new ManualRecipe("loom", "example:thread", 8, "example:cloth", 3, 0, 6);
        for (int available : new int[]{1, 4, 7, 8, 16}) {
            assertEquals(available < 8, small.preferredTo(large, available));
            assertEquals(available >= 8, large.preferredTo(small, available));
        }
    }

    @Test public void changingRecipeDuringPackingCannotSkipStart() {
        slots.input = slots.create("example:thread", 3);
        slots.restore(1, 1, 0, true);
        slots.activeRecipe = "example:original";
        custom = new ManualRecipe("loom", "example:thread", 3, "example:cloth", 1, 0, 2);
        custom.recipeId = "example:replacement";
        assertTrue(slots.tick());
        assertFalse(slots.started);
        assertEquals(0, slots.output.size);
        assertEquals(3, slots.input.size);
    }

    @Test public void customLoomBatchSurvivesLoadBeforeLevelAttachment() {
        slots.input = slots.create("example:thread", 3);
        slots.restore(1, 2, 0, true);
        custom = new ManualRecipe("loom", "example:thread", 3, "example:cloth", 1, 0, 4);
        assertTrue(slots.tick());
        assertTrue(slots.started);
        assertEquals(1, slots.passes);
        assertEquals(1, slots.packing);
        slots.tick();
        assertEquals(2, slots.passes);
        slots.restore(4, 0, 0, true);
        assertTrue(slots.tick());
        assertFalse(slots.started);
    }

    private ManualRecipe parse(String weaving) {
        String json = "{\"ingredient\":{\"item\":\"minecraft:string\"},\"result\":{\"id\":\"firstworks:cloth\"},"
                + "\"strokes\":7,\"weaving\":" + weaving + "}";
        return new ProcessSpec("loom_weaving", new com.google.gson.Gson().fromJson(json,
                com.google.gson.JsonObject.class)).manual;
    }

    @Test public void patternRepeatsIndependentlyOfShuttleAndSurvivesSync() {
        custom = parse("{\"passes\":5,\"pattern\":[\"B\",\"B\",\"A\"]}");
        assertEquals(5, custom.work);
        slots.input = slots.create("minecraft:string", 1);
        assertEquals("warp_a_12", LoomView.snapshot(slots).parts(0, 0)[0].model);
        for (int pass = 0; pass < 5; pass++) {
            slots.passes = pass;
            slots.started = true;
            slots.shuttle = .5F;
            StationView view = LoomView.snapshot(slots);
            StationView.Part[] parts = StationView.restore("loom", "", pass, view.total, 0,
                    view.grindingStart, view.features, view.secondary).parts(0, 0);
            assertEquals(pass == 2 ? "warp_a_12" : "warp_b_12", parts[0].model);
            assertEquals(pass % 2 == 0 ? -.1F : .1F, parts[parts.length - 1].offsetX, .001F);
        }
        slots.restore(4, 1, 1, true);
        assertTrue(slots.tick());
        assertEquals(1, slots.output.size);
        assertFalse(slots.started);
        assertEquals(0F, slots.shuttle, 0F);
        assertEquals(7, parse("{}").work);
        assertEquals("AB", parse("{}").pattern);
    }

    @Test public void rejectsBadPatternsAndPassCounts() {
        for (String value : new String[]{"{\"pattern\":[]}", "{\"pattern\":[\"AB\"]}",
                "{\"passes\":0}", "{\"passes\":65}"}) {
            try { parse(value); fail(value); } catch (com.google.gson.JsonParseException expected) {}
        }
    }

    private final java.util.List<StationCue> cues = new java.util.ArrayList<>();
    private final LoomInventory<Stack> slots = new LoomInventory<Stack>(new Stack("", 0, 0)) {
        @Override void cue(StationCue cue) { cues.add(cue); }
        int count(Stack stack) { return stack.size; }
        int limit(Stack stack) { return 64; }
        @Override ManualRecipe recipe(String id) { return custom == null ? super.recipe(id) : custom; }
        String id(Stack stack) { return stack.item; }
        Stack copy(Stack stack, int size) { return new Stack(stack.item, size, stack.component); }
        boolean same(Stack a, Stack b) { return a.item.equals(b.item) && a.component == b.component; }
        Stack create(String item, int size) { return new Stack(item, size, 0); }
        void consume(Stack stack, int amount) { stack.size -= amount; }
    };
    private final List<Stack> returned = new ArrayList<>();

    private final UUID player = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @Test public void soundsFollowAcceptedActionsRatherThanHeldSamples() {
        assertFalse(slots.insert(slots.create("minecraft:stick", 1), false));
        assertTrue(slots.insert(slots.create("minecraft:string", LoomData.COST), false));
        for (int tick = 0; tick < 8; tick++)
            assertTrue(slots.guide(player, tick, .3, .55, .3, true));
        assertFalse(slots.guide(player, 8, .3, .55, .3, true));
        assertTrue(slots.collect(true, returned::add));
        assertEquals(java.util.Arrays.asList(StationCue.LOOM_LOAD, StationCue.STROKE, StationCue.WITHDRAW), cues);
    }

    @Test public void framedTrackIntersectionsRotateAndStayInReach() {
        assertEquals(.3, LoomAim.intersect("north", .3, .55, -1, 0, 0, 1, 2).across, .001);
        assertEquals(.3, LoomAim.intersect("south", .7, .55, 2, 0, 0, -1, 2).across, .001);
        assertEquals(.3, LoomAim.intersect("east", 2, .55, .3, -1, 0, 0, 2).across, .001);
        assertEquals(.3, LoomAim.intersect("west", -1, .55, .7, 1, 0, 0, 2).across, .001);
        assertNull(LoomAim.intersect("north", .3, .55, -1, 0, 0, 1, 1));
        assertNull(LoomAim.intersect("north", .3, .55, -1, 0, 0, -1, 2));
        assertNull(LoomAim.intersect("north", .3, .55, -1, 1, 0, 0, 2));
        assertNull(LoomAim.intersect("north", 1.31, .55, -1, 0, 0, 1, 2));
        assertNull(LoomAim.intersect("north", .3, Double.NaN, -1, 0, 0, 1, 2));
    }

    @Test public void assistanceMaintainsGripAndAlternatesWithoutBypassingTimeOrOwnership() {
        java.util.Properties values = new java.util.Properties();
        assertFalse(new PortSettings(values).loomInputAssistance);
        values.setProperty("loomInputAssistance", "true");
        assertTrue(new PortSettings(values).loomInputAssistance);
        assertTrue(slots.insert(new Stack("firstworks:twine", 4, 0), false));
        assertFalse(slots.guide(player, 0, .9, .55, .28, true));
        long time = 1;
        for (int pass = 0; pass < 4; pass++) {
            for (int i = 0; i < 8; i++) {
                assertEquals(0, slots.packing);
                assertTrue(slots.guide(player, time, .3, .55, .28, true));
                assertFalse(slots.guide(player, time++, .3, .55, .28, true));
                assertFalse(slots.guide(other, time, .3, .55, .28, true));
            }
            assertEquals(6, slots.packing);
            for (int i = 0; i < 6; ++i) {
                assertFalse(slots.guide(player, time++, .3, .55, .28, true));
                slots.tick();
            }
        }
        assertEquals(1, slots.output.size);
        assertEquals(0, slots.input.size);
    }

    @Test public void fourFullPassesAndPackingConsumeExactlyOneBatch() {
        Stack twine = new Stack("firstworks:twine", 6, 7);
        assertTrue(slots.insert(twine, false));
        assertEquals(0, twine.size);
        long time = 1;
        assertTrue(slots.guide(player, time++, .3, .55, .28));
        for (int pass = 0; pass < 4; pass++) {
            double end = pass % 2 == 0 ? .7 : .3;
            for (int i = 0; i < 8; i++) {
                assertEquals(0, slots.packing);
                assertTrue(slots.guide(player, time, end, .55, .28));
                assertFalse(slots.guide(player, time++, end, .55, .28));
            }
            assertEquals(6, slots.packing);
            for (int tick = 0; tick < 6; tick++) {
                assertEquals(0, slots.output.size);
                assertEquals(pass, slots.passes);
                assertTrue(slots.tick());
                time++;
            }
        }
        assertEquals(2, slots.input.size);
        assertEquals(7, slots.input.component);
        assertEquals("firstworks:cloth", slots.output.item);
        assertTrue(slots.collect(false, returned::add));
        assertFalse(slots.collect(false, returned::add));
        assertEquals(1, returned.get(0).size);
        assertFalse(slots.guide(player, time, .3, .55, .28));
    }

    @Test public void gripNeedsValidHitAndExpiresForOtherPlayers() {
        Stack string = slots.create("minecraft:string", 4);
        assertTrue(slots.insert(string, true));
        assertEquals(4, string.size);
        assertFalse(slots.guide(player, 1, .7, .55, .28));
        assertFalse(slots.guide(player, 1, .3, .2, .28));
        assertFalse(slots.guide(player, 1, .3, .55, .72));
        assertFalse(slots.guide(player, 1, Double.NaN, .55, .28));
        assertTrue(slots.guide(player, 1, .3, .55, .28));
        assertFalse(slots.guide(other, 6, .3, .55, .28));
        assertFalse(slots.guide(other, 7, .7, .55, .28));
        assertTrue(slots.guide(other, 8, .35, .55, .28));
        assertFalse(slots.insert(string, false));
        assertTrue(slots.collect(true, returned::add));
        assertEquals(0, slots.shuttle, 0);
        assertEquals(4, returned.get(0).size);
    }

    @Test public void restoringDuringPackingFinishesOnceAndDropsTheGrip() {
        assertTrue(slots.insert(slots.create("minecraft:string", 4), false));
        slots.restore(3, 2, 0, true);
        assertTrue(slots.tick());
        assertEquals(0, slots.output.size);
        assertTrue(slots.tick());
        assertFalse(slots.tick());
        assertEquals(1, slots.output.size);
        assertEquals(0, slots.input.size);
        assertFalse(slots.started);
    }

    @Test public void onlyOwnerCanReleaseAndASecondSampleCannotEarnAnotherStep() {
        assertTrue(slots.insert(slots.create("minecraft:string", 4), true));
        assertTrue(slots.guide(player, 1, .3, .55, .28));
        slots.release(other);
        assertFalse(slots.guide(other, 2, .3, .55, .28));
        slots.release(player);
        assertFalse(slots.guide(other, 2, .7, .55, .28));
        assertTrue(slots.guide(other, 2, .3, .55, .28));
        slots.release(other);
        assertFalse(slots.guide(player, 2, .3, .55, .28));
    }
}
