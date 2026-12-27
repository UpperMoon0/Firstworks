package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.nstut.firstworks.HeatInventory.Station.*;

public class HeatInventoryTest {
    @Test public void carriedForgedBatchNeverFallsBackToCatalystFuelOrCrucible() {
        Stack forged = new Stack(HeatData.INGOT, 1);
        forged.steps = 1;
        assertFalse(slots.insertCarried(CRUCIBLE_FURNACE, forged, true));
        assertEquals(1, forged.count);
        assertEquals(0, slots.input.count);
        assertEquals(0, slots.mold.count);
        assertEquals(0, slots.fuel.count);
        slots.input = new Stack(HeatData.INGOT, 1);
        assertFalse(slots.insertCarried(STONE_ANVIL, forged, true));
        assertEquals(1, forged.count);
        slots.input = new Stack("", 0);
        assertTrue(slots.insertCarried(KILN, forged, true));
        assertEquals(0, forged.count);
        assertEquals(1, slots.input.count);
        assertEquals(1, slots.input.steps);
    }

    @Test public void forgedGripUsesEncodedBatchSizeAndRejectsMalformedOrIncompleteWorkpieces() {
        assertEquals(1, HeatInventory.workpieceCount("", 4));
        assertEquals(2, HeatInventory.workpieceCount("pack:recipe/subpath/2/flatten,draw", 6));
        assertEquals(0, HeatInventory.workpieceCount("pack:recipe/2/flatten,draw", 1));
        assertEquals(0, HeatInventory.workpieceCount("pack:recipe/0/flatten", 5));
        assertEquals(0, HeatInventory.workpieceCount("pack:recipe/not-a-number/flatten", 5));
        assertEquals(0, HeatInventory.workpieceCount("pack:recipe/2/", 5));
        assertEquals(0, HeatInventory.workpieceCount("broken", 5));
    }

    @Test public void stagedForgingClampsToTheLastModelAndKeepsFallback() {
        String json = "{'station':'stone_anvil','ingredient':{'item':'minecraft:iron_ingot'},"
                + "'result':{'id':'minecraft:iron_nugget'},'work':3,'forge':{'actions':['draw','bend','bend'],"
                + "'visual':{'type':'stages','models':['pack:forge_workpieces/start','pack:forge_workpieces/end']}}}";
        com.google.gson.Gson gson = new com.google.gson.Gson();
        ManualRecipe recipe = new ProcessSpec("workshop_processing",
                gson.fromJson(json, com.google.gson.JsonObject.class)).manual;
        assertEquals("pack:forge_workpieces/start", recipe.stage(0));
        assertEquals("pack:forge_workpieces/end", recipe.stage(2));
        StationView view = StationView.restore("stone_anvil", recipe.ingredient, 2, 3, 4, 0, 0, "", recipe.stage(2), "");
        assertEquals(recipe.ingredient, view.item);
        assertEquals(recipe.stage(2), ((ForgeStage) view).model);
        assertFalse(view.same(new ForgeStage(recipe.ingredient, 2, 3, 4, "", recipe.stage(0))));
        assertFalse(ForgeStage.valid("pack:forge_workpieces/../bad"));
        try {
            new ProcessSpec("workshop_processing", gson.fromJson(json.replace("forge_workpieces/", "item/"),
                    com.google.gson.JsonObject.class));
            fail("Unrestricted model path");
        } catch (com.google.gson.JsonParseException expected) {
            assertTrue(expected.getMessage().contains("stage"));
        }
    }

    @Test public void forgeWorkpieceBendsOnlyTheSecondHalfAndKeepsTheHammerHint() {
        slots.input = slots.create(HeatData.INGOT, 1);
        slots.heat(slots.input, 900, 10);
        StationView view = StationView.thermal(STONE_ANVIL, slots, 10);
        assertEquals("", view.item);
        StationView.Part[] original = view.parts(90, 0);
        assertEquals(2, original.length);
        assertTrue(original[0].emissive);
        assertEquals(.16F, original[0].scaleX, .001F);
        assertEquals(.16F, original[0].scaleZ, .001F);
        assertEquals(.24F, original[0].scaleY, .001F);
        assertEquals(-original[0].offsetX, original[1].offsetX, 0);
        String[] actions = {"flatten", "draw", "bend", "bend", "bend"};
        int flags = ForgeShape.BILLET.pack(actions, 3);
        StationView restored = StationView.restore("stone_anvil", "", 3, 5, 0, 0, flags, "");
        StationView.Part[] bent = StationView.withHint(restored.parts(0, 0),
                new StationView.Part[] {new StationView.Part("anvil_bend", .5F, .5F, .5F, 0, 0, true)});
        assertEquals(3, bent.length);
        assertEquals(0, bent[0].tilt, 0);
        assertEquals(25, bent[1].tilt, 0);
        assertEquals(.192F, bent[0].scaleX, .001F);
        assertEquals(.173F, bent[0].scaleZ, .002F);
        assertEquals(.18F, bent[0].scaleY, .001F);
        assertFalse(bent[1].emissive);
        assertEquals(60, ForgeShape.parts(ForgeShape.BILLET.pack(actions, 5), 0, false)[1].tilt, 0);
    }

    @Test public void forgePlateUsesHalfHeightAndRejectsInvalidDimensions() {
        com.google.gson.JsonObject data = new com.google.gson.JsonObject();
        data.addProperty("initial_profile", "plate");
        int shape = new ForgeShape(data).pack(new String[0], 0);
        assertEquals(.12F, ForgeShape.parts(shape, 0, false)[0].scaleY, .001F);
        data.addProperty("length", .61F);
        try {
            new ForgeShape(data);
            fail("Oversized billet");
        } catch (com.google.gson.JsonParseException expected) {
            assertTrue(expected.getMessage().contains("length"));
        }
    }

    private String hint(boolean hammer, boolean locked, int seconds) {
        return slots.anvilHint("draw", hammer, 5L, locked, recipe -> seconds,
                (key, args) -> key + java.util.Arrays.toString(args));
    }

    @Test public void guidanceFollowsSuccessfulStrikesAndRejectsStaleProgress() {
        assertEquals("jade.firstworks.workshop.empty[]", hint(true, false, 0));
        slots.input = new Stack(HeatData.INGOT, 1);
        assertEquals("hint.firstworks.anvil.hammer[]", hint(false, false, 0));
        assertEquals("hint.firstworks.anvil.reheat[]", hint(true, false, 0));
        assertEquals("hint.firstworks.anvil.locked[]", hint(true, true, 0));
        slots.heat(slots.input, 900, 5);
        String[] actions = HeatData.FASTENER_ACTIONS;
        assertEquals("hint.firstworks.anvil.action[action.firstworks.draw[], action.firstworks."
                + actions[0] + "[], 12]", hint(true, false, 12));
        assertFalse(slots.strike("none", 5));
        assertTrue(hint(true, false, -1).startsWith("hint.firstworks.anvil.action_cold["));
        assertTrue(slots.strike(actions[0], 5));
        assertTrue(hint(true, false, 5).contains("action.firstworks." + actions[1]));
        slots.cancelled = true;
        assertEquals("hint.firstworks.cancelled[]", hint(true, false, 2));
        slots.input.steps = actions.length;
        assertEquals("hint.firstworks.unsupported[]", hint(true, false, 2));
        slots.output = new Stack("firstworks:copper_fasteners", 1);
        assertEquals("hint.firstworks.collect[]", hint(false, false, 2));
    }

    @Test public void guidanceChecksInputBeforeSuggestingTools() {
        slots.input = new Stack("minecraft:dirt", 1);
        assertEquals("hint.firstworks.unsupported[]", hint(false, false, -1));
        slots.input = new Stack(HeatData.INGOT, 2);
        assertEquals("hint.firstworks.input_count[2, 1]", hint(false, false, -1));
    }

    @Test public void visibleHeatUpdatesOnlyWhenGlowChanges() {
        assertSame(StationView.EMPTY, StationView.thermal(KILN, slots, 0));
        slots.input = slots.create(HeatData.INGOT, 1);
        slots.heat(slots.input, 900, 10);
        StationView initial = StationView.thermal(KILN, slots, 10);
        assertTrue(initial.glow > 0);
        assertTrue(initial.same(StationView.thermal(KILN, slots, 11)));
        assertEquals(0, StationView.thermal(KILN, slots, 4000).glow);
        slots.output = slots.create("example:billet", 1);
        assertEquals("example:billet", StationView.thermal(CRUCIBLE_FURNACE, slots, 4000).item);
    }

    @Test public void embersTrackBurnEvenWithNoInputOrResidualHeat() {
        slots.burn = 1;
        StationView burning = StationView.thermal(KILN, slots, 0);
        assertTrue(burning.parts(0, 0)[0].emissive);
        slots.burn = 0;
        slots.input = slots.create(HeatData.INGOT, 1);
        slots.heat(slots.input, 900, 1);
        StationView cooling = StationView.thermal(KILN, slots, 1);
        assertTrue(cooling.glow > 0);
        assertEquals(0, cooling.parts(0, 0).length);
    }

    @Test public void bellowsReturnToRestAfterTenTicks() {
        StationView press = new StationView("bellows", "", 1, 1, 0);
        StationView.Part[] parts = press.parts(90, 5);
        assertEquals(.58F, parts[0].scaleY, .001F);
        assertEquals(.19F, parts[0].y - .31F * parts[0].scaleY, .001F);
        assertEquals(.30F, parts[1].y, .001F);
        assertEquals(90F, parts[1].rotation, 0);
        assertEquals(1F, press.parts(90, 10)[0].scaleY, 0);
        assertEquals(.5F, press.parts(90, 10)[1].y, 0);
    }

    @Test public void castingOnlyPoursAfterHalfwayAndRetainsBilletWithoutDoubleRendering() {
        slots.mold = new Stack("firstworks:casting_mold", 1);
        slots.input = new Stack(HeatData.RAW, 6);
        ManualRecipe recipe = slots.castingRecipe(slots.input);
        slots.burn = 100;
        slots.temperature = recipe.minimum;
        slots.progress = recipe.work / 2;
        StationView half = StationView.thermal(CRUCIBLE_FURNACE, slots, 0);
        assertEquals("", half.item);
        assertEquals(2, half.parts(0, 0).length);
        slots.progress++;
        StationView poured = StationView.thermal(CRUCIBLE_FURNACE, slots, 0);
        assertFalse(poured.same(half));
        assertTrue(poured.parts(0, 0)[2].emissive);
        slots.temperature--;
        StationView paused = StationView.thermal(CRUCIBLE_FURNACE, slots, 0);
        assertEquals(HeatData.RAW, paused.item);
        assertEquals(1, paused.parts(0, 0).length);
        slots.output = new Stack("firstworks:cast_copper_billet", 1);
        StationView done = StationView.thermal(CRUCIBLE_FURNACE, slots, 0);
        assertEquals("", done.item);
        assertFalse(done.parts(0, 0)[1].emissive);
        slots.mold = new Stack("example:custom", 1);
        StationView custom = StationView.thermal(CRUCIBLE_FURNACE, slots, 0);
        assertEquals(slots.output.item, custom.item);
        assertEquals(slots.mold.item, custom.secondary);
        assertEquals(0, custom.parts(0, 0).length);
    }

    @Test public void bellowsReadoutDistinguishesMissingFurnaceFromEmptyReserve() {
        StationReadout view = new StationReadout();
        Airflow.Grid grid = new Airflow.Grid();
        Airflow.Tank source = new Airflow.Tank();
        view.network(grid, source, false);
        assertEquals("jade.firstworks.bellows.disconnected", view.lines.get(1)[0]);
        grid.pipes.add(new Airflow.Tank());
        source.amount = 21;
        view.network(grid, source, false);
        String[] reserve = view.lines.get(2);
        assertEquals("jade.firstworks.bellows.air_reserve", reserve[0]);
        assertArrayEquals(new Object[]{"21", "500"}, StationReadout.arguments(reserve, id -> id, id -> id));
        assertEquals(21f / 500, StationReadout.progress(reserve), 0.0001f);
        assertEquals("jade.firstworks.air.production", view.lines.get(3)[0]);
    }

    private final Airflow.Tank pump = new Airflow.Tank();
    private boolean blow(long now) {
        if (slots.burn <= 0) return false;
        Airflow.Grid grid = new Airflow.Grid();
        grid.sinks.add(slots.air);
        return grid.pump(pump, now, 20, 250, 500, 100, 250);
    }

    static final class Stack {
        boolean fasteners;
        String item;
        int count, steps, maximum;
        double degrees;
        long time;

        Stack(String item, int count) {
            this.item = item;
            this.count = count;
        }
    }

    private final java.util.List<StationCue> cues = new java.util.ArrayList<>();
    private boolean veto, catalystRequired;
    private ManualRecipe selectedCast;

    @Test public void restorePreservesHighConfiguredTemperaturesAndRejectsInvalidData() {
        assertEquals(1700, HeatInventory.restoredTemperature(1700), 0);
        assertEquals(5000, HeatInventory.restoredTemperature(6000), 0);
        assertEquals(20, HeatInventory.restoredTemperature(Double.NaN), 0);
    }

    @Test public void progressPinsOriginalRecipeBeforePrioritySelection() {
        ManualRecipe original = slots.anvilRecipe(new Stack(HeatData.INGOT, 1));
        original.recipeId = "example:path/original";
        String signature = HeatInventory.signature(original);
        ManualRecipe other = slots.anvilRecipe(new Stack(HeatData.INGOT, 1));
        other.recipeId = "example:path/other";
        other.priority = original.priority + 1;
        assertTrue(other.preferredTo(original));
        assertFalse(other.matchesWorkpiece(signature));
        assertTrue(original.matchesWorkpiece(signature));
        assertTrue(other.matchesWorkpiece(""));
    }

    @Test public void changingCastRestartsWorkAndChecksCancellation() {
        slots.input = new Stack(HeatData.RAW, 1);
        slots.burn = 10;
        selectedCast = new ManualRecipe("crucible_furnace", HeatData.RAW, 1, "example:one", 1, 0, 2);
        selectedCast.recipeId = "example:one";
        slots.tick(CRUCIBLE_FURNACE, 0);
        assertEquals(1, slots.progress);
        assertTrue(slots.insert(CRUCIBLE_FURNACE, new Stack(HeatData.RAW, 1), false));
        selectedCast = new ManualRecipe("crucible_furnace", HeatData.RAW, 2, "example:two", 1, 0, 2);
        selectedCast.recipeId = "example:two";
        veto = true;
        slots.tick(CRUCIBLE_FURNACE, 1);
        assertTrue(slots.cancelled);
        assertEquals(0, slots.progress);
        assertEquals(0, slots.output.count);
        assertEquals(2, slots.input.count);
    }

    @Test public void kilnHeatsShortLivedWorkpiecesAtTheConfiguredRate() {
        int ticks = PortSettings.active.kilnHeatingTicks;
        for (int count : new int[]{1, 2}) {
            slots.input = new Stack("example:fast_cooling", count);
            if (count > 1) slots.input.steps = 1;
            int duration = ticks * count;
            slots.burn = duration + 1;
            double range = slots.maximum(slots.input) - 20;
            for (int i = 1; i <= duration; i++) {
                slots.tick(KILN, i);
                assertEquals(20 + range * i / duration, slots.heat(slots.input, i), 1e-6);
            }
            // Unloaded time still cools the batch before the next burning tick.
            slots.tick(KILN, duration + 500);
            assertEquals(20 + range / duration, slots.heat(slots.input, duration + 500), 1e-6);
        }
    }

    @Test public void kilnValidatesWorkpieceWithoutAnvilCatalyst() {
        catalystRequired = true;
        Stack unfinished = new Stack(HeatData.INGOT, 1);
        unfinished.steps = 1;
        assertEquals(1, slots.space(STONE_ANVIL, unfinished));
        assertEquals(1, slots.space(KILN, unfinished));
        unfinished.steps = 100;
        assertEquals(0, slots.space(KILN, unfinished));
        assertFalse(slots.insert(STONE_ANVIL, unfinished, false));
        unfinished.steps = 1;
        assertTrue(slots.insert(STONE_ANVIL, unfinished, false));
        assertEquals(1, slots.input.steps);
        assertEquals("hint.firstworks.catalyst[1]", hint(true, false, 0));
        assertTrue(slots.insert(STONE_ANVIL, new Stack(HeatData.INGOT, 1), false));
        assertEquals(1, slots.take().count);
        StationSlots<Stack> automation = new StationSlots<>(slots, () -> "stone_anvil", () -> {});
        assertEquals(1, automation.insert(1, new Stack(HeatData.INGOT, 2), 2, false, false));
        assertEquals(1, slots.input.steps);
    }
    private final HeatInventory<Stack> slots = new HeatInventory<Stack>(new Stack("", 0)) {
        @Override void cue(StationCue cue) { cues.add(cue); }
        @Override boolean event(String name, boolean start, String id, Stack input, Stack output, Stack catalyst) {
            return start && veto;
        }
        @Override ManualRecipe offered(String station, Stack stack) {
            if (station.equals("crucible_furnace") && stack.item.equals("example:both")) {
                ManualRecipe recipe = new ManualRecipe(station, stack.item, 2, "example:product", 1, 0, 3);
                recipe.catalyst = stack.item;
                return recipe;
            }
            ManualRecipe offered = super.offered(station, stack);
            if (offered != null && catalystRequired) offered.catalyst = HeatData.INGOT;
            return offered;
        }
        @Override ManualRecipe castingRecipe(Stack stack) {
            return selectedCast == null ? super.castingRecipe(stack) : selectedCast;
        }
        @Override ManualRecipe anvilRecipe(Stack stack, String action) {
            if (catalystRequired && mold.count == 0) return null;
            if (stack.item.equals("example:smash"))
                return new ManualRecipe("stone_anvil", stack.item, 1, "example:dust", 1, 0, 2);
            ManualRecipe base = super.anvilRecipe(stack, action);
            if (base == null || !stack.item.equals(HeatData.INGOT)) return base;
            ManualRecipe parts = new ManualRecipe("stone_anvil", stack.item, 1, "firstworks:copper_fasteners",
                    HeatData.FASTENERS, 0, 1);
            base.recipeId = "firstworks:copper_plate";
            parts.recipeId = "firstworks:copper_fasteners";
            parts.shape = base.shape;
            parts.minimum = base.minimum;
            parts.heatTicks = base.heatTicks;
            parts.actions = HeatData.FASTENER_ACTIONS;
            if (stack.steps > 0) return stack.fasteners ? parts : base;
            return parts.preferredForStrike(base, 1, action) ? parts : base;
        }
        @Override boolean catalyst(String station, String item) {
            return catalystRequired && item.equals(HeatData.INGOT) || item.equals("example:dual") || item.equals("example:both") || super.catalyst(station, item);
        }
        int count(Stack stack) { return stack.count; }
        int limit(Stack stack) { return 64; }
        String id(Stack stack) { return stack.item; }
        Stack copy(Stack stack, int size) {
            Stack copy = create(stack.item, size);
            copy.steps = stack.steps;
            copyHeat(stack, copy, stack.time);
            return copy;
        }
        boolean same(Stack a, Stack b) { return a.item.equals(b.item); }
        Stack create(String item, int size) { return new Stack(item, size); }
        void consume(Stack stack, int amount) { stack.count -= amount; }
        int duration(Stack stack) { return "coal".equals(stack.item) || "example:dual".equals(stack.item) ? 1600 : 0; }
        Stack remainder(Stack stack) { return create("", 0); }
        void drop(Stack stack) { fail("unexpected spill"); }
        @Override int capacity(Stack stack) {
            return "example:fast_cooling".equals(stack.item) ? 300 : super.capacity(stack);
        }
        double heat(Stack stack, long now) {
            return cooled(stack.degrees, stack.time, now, maximum(stack), capacity(stack));
        }
        int maximum(Stack stack) { return stack.maximum == 0 ? PortSettings.active.maximum(stack.item) : stack.maximum; }
        void heat(Stack stack, double value, long now) {
            stack.maximum = PortSettings.active.maximum(stack.item);
            stack.degrees = Math.min(stack.maximum, value);
            stack.time = now;
        }
        void copyHeat(Stack source, Stack target, long now) {
            target.maximum = maximum(source);
            target.degrees = heat(source, now);
            target.time = now;
        }
        int worked(Stack stack) { return stack.steps; }
        void remember(Stack stack, ManualRecipe recipe, int steps) { stack.steps = steps; stack.fasteners = recipe.actions == HeatData.FASTENER_ACTIONS; }
        void eraseHeat(Stack stack, boolean cold) { stack.degrees = 20; }
    };

    @Test public void heatPreviewPrefersUsableRecipeUnlessProgressPinsAnother() {
        ManualRecipe single = new ManualRecipe("stone_anvil", HeatData.INGOT, 1, "example:a", 1, 0, 2);
        single.recipeId = "example:tools/single";
        single.heatTicks = 1200;
        single.actions = new String[]{"draw", "bend"};
        ManualRecipe batch = new ManualRecipe("stone_anvil", HeatData.INGOT, 3, "example:b", 1, 0, 2);
        batch.recipeId = "example:tools/batch";
        batch.heatTicks = 1800;
        batch.actions = new String[]{"draw", "flatten"};
        batch.priority = 100;
        assertTrue(single.smallerThan(batch));
        assertFalse(batch.smallerThan(single));
        assertTrue(batch.previewOver(null, 1, ""));
        assertTrue(single.previewOver(batch, 1, ""));
        assertFalse(batch.previewOver(single, 1, ""));
        assertTrue(batch.previewOver(single, 3, ""));
        batch.catalyst = "example:flux";
        assertFalse(batch.previewOver(single, 3, ""));
        String pinned = HeatInventory.signature(batch);
        assertFalse(single.previewOver(null, 3, pinned));
        assertTrue(batch.previewOver(null, 3, pinned));
        assertFalse(single.previewOver(null, 3, "malformed"));
    }

    @Test public void simpleAnvilSmashDoesNotRequireAForgeZoneOrEmitForgeSparks() {
        slots.input = new Stack("example:smash", 2);
        veto = true;
        assertFalse(slots.strike("none", 1));
        assertTrue(slots.cancelled);
        assertTrue(cues.isEmpty());
        veto = false;
        assertTrue(slots.strike("none", 2));
        assertFalse(slots.cancelled);
        assertEquals(StationCue.SMASH, cues.get(0));
        assertEquals(1.35F, StationCue.SMASH.pitch, .001F);
        StationCue.SMASH.particles((type, x, y, z, n, dx, dy, dz, speed) -> fail("Unexpected sparks"), 0, 0);
        assertTrue(slots.strike("none", 3));
        assertEquals("example:dust", slots.output.item);
        assertEquals(1, slots.input.count);
    }

    @Test public void finishedOutputPrecedesLoadingMoreFuel() {
        slots.output = new Stack("example:finished", 1);
        Stack coal = new Stack("coal", 2);
        assertEquals(HeatInventory.Use.COLLECT, slots.use(KILN, coal, false, false, false, false));
        assertEquals(2, coal.count);
        assertEquals(HeatInventory.Use.IGNITE_MAIN, slots.use(KILN, coal, false, false, true, false));
        assertEquals(HeatInventory.Use.INSERTED, slots.use(KILN, coal, false, true, false, false));
        assertEquals(1, coal.count);
        assertEquals("example:finished", slots.take().item);
    }

    @Test public void rejectedMainHandAllowsIgnitionOrDefaultCollection() {
        Stack unrelated = new Stack("example:unrelated", 2);
        slots.input = new Stack(HeatData.INGOT, 1);
        assertEquals(HeatInventory.Use.COLLECT, slots.use(KILN, unrelated, false, false, false, false));
        assertEquals(HeatInventory.Use.IGNITE_OFF, slots.use(KILN, unrelated, false, false, false, true));
        assertEquals(HeatInventory.Use.IGNITE_MAIN, slots.use(KILN, unrelated, false, false, true, true));
        assertEquals(HeatInventory.Use.PASS, slots.use(STONE_ANVIL, unrelated, false, false, false, false));
        assertEquals(HeatInventory.Use.COLLECT, slots.use(STONE_ANVIL, unrelated, false, true, false, false));
        slots.output = new Stack("example:finished", 1);
        assertEquals(HeatInventory.Use.COLLECT, slots.use(STONE_ANVIL, unrelated, false, false, false, false));
        assertEquals("example:finished", slots.take().item);
        assertEquals(2, unrelated.count);
        Stack coal = new Stack("coal", 1);
        assertEquals(HeatInventory.Use.INSERTED, slots.use(KILN, coal, false, false, false, true));
        assertEquals(0, coal.count);
    }

    @Test public void automationAndSuccessfulBellowsBlowsClearTheCrucibleVeto() {
        slots.cancelled = true;
        StationSlots<Stack> furnace = new StationSlots<>(slots, () -> "crucible_furnace", () -> {});
        Stack coal = new Stack("coal", 1);
        Runnable undo = furnace.snapshot();
        assertEquals(1, furnace.insert(2, coal, 1, false, true));
        assertTrue(slots.cancelled);
        assertEquals(1, furnace.insert(2, coal, 1, false, false));
        assertFalse(slots.cancelled);
        undo.run();
        assertTrue(slots.cancelled);
        assertFalse(blow(1));
        assertTrue(slots.cancelled);
        slots.burn = 100;
        assertTrue(blow(2));
        assertTrue(slots.cancelled); // Passive air transfers must not retry a vetoed recipe.
    }

    @Test public void offhandHammerYieldsToInsertionAndOutput() {
        Stack bare = new Stack("", 0);
        assertTrue(slots.useOffhandHammer(bare));
        assertFalse(slots.useOffhandHammer(new Stack(HeatData.INGOT, 1)));
        assertFalse(slots.useOffhandHammer(new Stack("example:dual", 1)));
        assertTrue(slots.useOffhandHammer(new Stack("example:irrelevant", 1)));
        slots.output = new Stack("example:product", 1);
        assertFalse(slots.useOffhandHammer(bare));
        assertFalse(slots.useOffhandHammer(new Stack("example:irrelevant", 1)));
    }

    @Test public void storedMaterialsRequireSneakingExceptAtKilnAndRetainSourceLimits() {
        slots.input = new Stack(HeatData.INGOT, 1);
        slots.mold = new Stack("example:mold", 1);
        assertFalse(slots.canCollect(STONE_ANVIL, false));
        assertFalse(slots.canCollect(CRUCIBLE_FURNACE, false));
        assertTrue(slots.canCollect(STONE_ANVIL, true));
        assertTrue(slots.canCollect(KILN, false));
        slots.output = new Stack("example:result", 1);
        assertTrue(slots.canCollect(CRUCIBLE_FURNACE, false));
        assertSame(slots.output, slots.next());
        Stack treated = new Stack("example:treated", 4);
        assertEquals(64, slots.sourceLimit(KILN, slots.output, treated));
        assertEquals(1, slots.sourceLimit(KILN, slots.input, treated));
        assertEquals(1, slots.sourceLimit(CRUCIBLE_FURNACE, slots.mold, treated));
        assertEquals(64, slots.sourceLimit(CRUCIBLE_FURNACE, slots.input, treated));
        treated.steps = 1;
        assertEquals(4, slots.sourceLimit(KILN, slots.input, treated));
        assertEquals(4, slots.sourceLimit(STONE_ANVIL, slots.input, treated));
    }

    @Test public void sneakingDoesNotFireBellowsAndSupportsEitherHammerHand() {
        Stack fuel = new Stack("coal", 1);
        assertFalse(slots.sneakUse(null, fuel, false, false, false));
        assertTrue(slots.sneakUse(CRUCIBLE_FURNACE, fuel, false, false, false));
        slots.fuel = new Stack("example:dual", 1);
        assertFalse(slots.sneakUse(KILN, fuel, false, false, false));
        assertTrue(slots.sneakUse(KILN, slots.input, true, false, false));
        assertTrue(slots.sneakUse(STONE_ANVIL, slots.input, false, false, true));
        assertTrue(slots.sneakUse(STONE_ANVIL, new Stack("firstworks:stone_hammer", 1), false, true, false));
        assertFalse(slots.sneakUse(STONE_ANVIL, slots.input, false, false, false));
    }

    @Test public void crucibleFillsInputBeforeMoldAndReservesFinishedOutput() {
        Stack dual = new Stack("example:both", 4);
        for (int i = 0; i < 3; i++) assertTrue(slots.insert(CRUCIBLE_FURNACE, dual, false));
        assertEquals(2, slots.input.count);
        assertEquals(1, slots.mold.count);
        slots.output = new Stack("example:product", 1);
        slots.mold = new Stack("", 0);
        assertFalse(slots.insert(CRUCIBLE_FURNACE, dual, false));
        assertFalse(slots.insert(CRUCIBLE_FURNACE, new Stack("firstworks:casting_mold", 1), false));
        assertEquals(1, dual.count);
        assertTrue(slots.insert(CRUCIBLE_FURNACE, new Stack("coal", 1), false));
    }

    @Test public void sneakInsertionDisambiguatesCrucibleFuelFromCatalyst() {
        Stack dual = new Stack("example:dual", 2);
        assertTrue(slots.insert(CRUCIBLE_FURNACE, dual, false, true));
        assertEquals(1, slots.fuel.count);
        assertEquals(0, slots.mold.count);
        assertTrue(slots.insert(CRUCIBLE_FURNACE, dual, false, false));
        assertEquals(1, slots.mold.count);
        assertEquals(0, dual.count);
    }

    @Test public void fuelRollsOverOnLastTickAndNeedsManualRestart() {
        Stack coal = new Stack("coal", 3);
        assertFalse(slots.insert(STONE_ANVIL, coal, false));
        assertTrue(slots.insert(KILN, coal, false));
        assertTrue(slots.insert(KILN, coal, false));
        assertFalse(blow(0));
        assertTrue(slots.ignite());
        assertFalse(slots.ignite());
        for (int i = 1; i <= 1599; i++) slots.tick(KILN, i);
        assertEquals(1, slots.burn);
        slots.tick(KILN, 1600);
        assertEquals(1600, slots.burn);
        assertEquals(0, slots.fuel.count);
        for (int i = 1601; i <= 3200; i++) slots.tick(KILN, i);
        slots.insert(KILN, coal, false);
        slots.tick(KILN, 3201);
        assertEquals(java.util.Collections.singletonList(StationCue.IGNITE), cues);
        assertEquals(0, slots.burn);
    }

    @Test public void ambientParticlesTrackBurnAndPressureWithoutDisplayItems() {
        assertEquals(0, StationView.thermal(CRUCIBLE_FURNACE, slots, 0).flameChance());
        slots.burn = 5;
        assertTrue(StationView.thermal(KILN, slots, 0).smoking());
        for (int boost : new int[]{0, 1, 319, 320}) {
            slots.air.amount = boost;
            StationView view = StationView.thermal(CRUCIBLE_FURNACE, slots, 0);
            assertEquals(boost < 100 ? 2 : 1, view.flameChance());
            assertEquals(boost == 0 ? 0 : boost < 100 ? 3 : 2, view.sparkChance());
            assertEquals(0, view.parts(0, 0).length);
            java.util.List<StationCue.Particle> particles = new java.util.ArrayList<>();
            StationCue.ambient(view, n -> 0, () -> .5, (type, y, vx, vy, vz) -> particles.add(type));
            assertEquals(StationCue.Particle.FLAME, particles.get(0));
            assertEquals(boost > 0, particles.contains(StationCue.Particle.LAVA));
        }
    }

    @Test public void bellowsAndStrikeParticlesHaveSeparateOrigins() {
        java.util.List<StationCue.Particle> caught = new java.util.ArrayList<>();
        StationCue.Burst record = (type, x, y, z, n, dx, dy, dz, speed) -> {
            caught.add(type);
            if (type == StationCue.Particle.CLOUD) {
                assertEquals(.02, x, .0001);
                assertEquals(5, n);
            } else if (type == StationCue.Particle.FLAME) {
                assertEquals(-.5, x, .0001);
                assertEquals(3, n);
            } else {
                assertEquals(.72, y, .0001);
                assertEquals(3, n);
            }
        };
        StationCue.BELLOWS.particles(record, -1, 0);
        StationCue.strike("draw").particles(record, 0, 0);
        assertEquals(java.util.Arrays.asList(StationCue.Particle.CLOUD, StationCue.Particle.FLAME,
                StationCue.Particle.CRIT), caught);
        assertTrue(StationCue.strike("draw").pitch > StationCue.strike("flatten").pitch);
        assertTrue(StationCue.strike("flatten").pitch > StationCue.strike("bend").pitch);
    }

    @Test public void airDepletionPausesCastingAndRemovalResetsWork() {
        slots.input = new Stack(HeatData.RAW, 6);
        slots.mold = new Stack("firstworks:casting_mold", 1);
        slots.burn = 3200;
        for (int i = 0; i < 800; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(800, slots.temperature, 0);
        assertEquals(0, slots.progress);
        assertTrue(blow(800));
        assertFalse(blow(801));
        for (int i = 800; i < 1084; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(0, slots.progress);
        slots.tick(CRUCIBLE_FURNACE, 1084);
        assertEquals(1, slots.progress);
        slots.air.amount = 0;
        slots.tick(CRUCIBLE_FURNACE, 1085);
        assertEquals(1084.75, slots.temperature, 0);
        assertEquals(1, slots.progress);
        assertTrue(blow(1086));
        for (int i = 1086; i < 1609; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(3, slots.input.count);
        assertEquals("firstworks:cast_copper_billet", slots.output.item);
        for (int i = 1609; i < 1860; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(3, slots.input.count);
        assertEquals(1, slots.take().count);
        assertTrue(blow(1860));
        for (int i = 1860; i < 1940; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertTrue(slots.progress > 0);
        assertEquals("firstworks:casting_mold", slots.take().item);
        assertEquals(0, slots.progress);
    }

    @Test public void reheatingPreservesWorkAndBothProductsCarryHeat() {
        Stack billet = new Stack("firstworks:annealed_copper_billet", 1);
        assertTrue(slots.insert(STONE_ANVIL, billet, false));
        assertFalse(slots.strike("flatten", 0));
        slots.heat(slots.input, 500, 1);
        assertFalse(slots.strike("bend", 1));
        assertTrue(slots.strike("flatten", 1));
        assertFalse(slots.strike("draw", 1));
        assertFalse(slots.strike("draw", 2));
        Stack unfinished = slots.take();
        assertEquals(1, unfinished.steps);
        assertTrue(slots.insert(KILN, unfinished, false));
        slots.burn = 600;
        for (int i = 4000; i < 4600; i++) slots.tick(KILN, i);
        assertEquals(1100, slots.heat(slots.input, 4599), 0.001);
        assertEquals(12, slots.light(KILN, 4599));
        assertTrue(slots.insert(STONE_ANVIL, slots.take(), false));
        assertTrue(slots.strike("draw", 4600));
        assertTrue(slots.strike("bend", 4601));
        assertTrue(slots.strike("flatten", 4602));
        assertEquals(HeatData.INGOT, slots.next().item);
        assertTrue(slots.insert(STONE_ANVIL, slots.take(), false));
        assertTrue(slots.strike("flatten", 4603));
        assertTrue(slots.strike("draw", 4604));
        assertTrue(slots.strike("flatten", 4605));
        assertEquals("firstworks:copper_plate", slots.next().item);
        assertFalse(slots.insert(STONE_ANVIL, slots.take(), false));
        Stack fresh = new Stack(HeatData.INGOT, 1);
        slots.heat(fresh, 1100, 4599);
        assertTrue(slots.insert(STONE_ANVIL, fresh, false));
        assertTrue(slots.strike("draw", 4606));
        assertFalse(slots.strike("draw", 4607));
        assertTrue(slots.strike("flatten", 4607));
        assertTrue(slots.strike("bend", 4608));
        assertEquals("firstworks:copper_fasteners", slots.output.item);
        assertEquals(8, slots.output.count);
        assertEquals(1097.3, slots.heat(slots.output, 4608), 0.001);
        assertEquals(20, slots.heat(slots.output, 8205), 0);
    }

    @Test public void onlyExposedWorkingSurfacesCount() {
        double top = 10.6 / 16;
        assertEquals("flatten", HeatInventory.action("north", 6.0 / 16, top, 0.5));
        assertEquals("draw", HeatInventory.action("north", 10.0 / 16, top, 0.5));
        assertEquals("none", HeatInventory.action("north", 0.5, top, 0.1));
        assertEquals("none", HeatInventory.action("north", 0.5, 9.7 / 16, 3.0 / 16));
        assertEquals("bend", HeatInventory.action("north", 0.5, 9.7 / 16, 0.1));
        assertEquals("bend", HeatInventory.action("south", 0.5, 9.7 / 16, 0.9));
        assertEquals("bend", HeatInventory.action("west", 0.1, 9.7 / 16, 0.5));
        assertEquals("bend", HeatInventory.action("east", 0.9, 9.7 / 16, 0.5));
    }

    @Test public void automationSplitsFuelMoldAndOreAndRestoresSnapshot() {
        StationSlots<Stack> furnace = new StationSlots<>(slots, () -> "crucible_furnace", () -> {});
        Stack raw = new Stack(HeatData.RAW, 4);
        Stack mold = new Stack("firstworks:casting_mold", 2);
        Stack fuel = new Stack("coal", 16);
        Runnable restore = furnace.snapshot();
        assertEquals(4, furnace.size());
        assertEquals(0, furnace.insert(2, raw, 4, false, false));
        assertEquals(0, furnace.insert(3, fuel, 16, false, false));
        assertEquals(1, furnace.insert(1, mold, 2, false, false));
        assertEquals(4, furnace.insert(0, raw, 4, false, false));
        assertEquals(16, furnace.insert(2, fuel, 16, false, false));
        assertEquals(0, furnace.extract(0, 4, false, false));
        assertEquals(0, furnace.extract(1, 1, false, false));
        assertEquals(0, furnace.extract(2, 1, false, false));
        restore.run();
        for (int i = 0; i < 4; i++) assertEquals(0, furnace.get(i).count);
    }

    @Test public void automationTreatsWholeBatchBeforeSplittingAndCanRollback() {
        StationSlots<Stack> kiln = new StationSlots<>(slots, () -> "kiln", () -> {}, (source, limit) -> {
            Stack treated = new Stack("example:tempered", 4);
            return limit.applyAsInt(treated) < treated.count ? source : treated;
        });
        Stack original = new Stack("example:hot", 2);
        slots.output = original;
        slots.cancelled = true;
        assertEquals("example:tempered", kiln.preview(3).item);
        assertEquals(4, kiln.extract(3, 10, false, true));
        assertSame(original, slots.output);
        assertTrue(slots.cancelled);
        Runnable rollback = kiln.snapshot();
        assertEquals(1, kiln.extract(3, 1, false, false));
        assertEquals("example:tempered", slots.output.item);
        assertEquals(3, slots.output.count);
        assertFalse(slots.cancelled);
        rollback.run();
        assertSame(original, slots.output);
        assertTrue(slots.cancelled);

        assertEquals(1, kiln.slotLimit(0));
        slots.input = new Stack("example:hot", 1);
        assertSame(slots.input, kiln.preview(0));
        assertSame(slots.input, kiln.drop(slots.input, KILN));
        assertEquals("example:tempered", kiln.drop(slots.output, KILN).item);
        slots.input = new Stack("example:workpiece", 3);
        slots.input.steps = 1;
        assertEquals(3, kiln.slotLimit(0));
        assertEquals(0, kiln.extract(0, 2, false, false));
        StationSlots<Stack> furnace = new StationSlots<>(slots, () -> "crucible_furnace", () -> {});
        assertEquals(1, furnace.slotLimit(1));
        assertEquals(64, furnace.slotLimit(0));
    }

    @Test public void automatedWorkpieceRetainsHeatAndProgress() {
        StationSlots<Stack> anvil = new StationSlots<>(slots, () -> "stone_anvil", () -> {});
        Stack input = new Stack(HeatData.INGOT, 1);
        input.steps = 2;
        slots.heat(input, 750, 100);
        assertEquals(1, anvil.insert(0, input, 1, false, false));
        assertEquals(750, slots.heat(anvil.get(0), 100), 0);
        assertEquals(2, anvil.get(0).steps);
        assertEquals(1, anvil.extract(0, 1, false, true));
        assertEquals(1, anvil.extract(0, 1, false, false));
        assertEquals(0, anvil.get(0).count);
    }

    private StationReadout readHeat(HeatInventory.Station station, boolean protection, boolean locked, int choices) {
        StationReadout view = new StationReadout();
        view.heat(slots, station, 10, protection, locked, slots.input.degrees > 20, choices);
        return view;
    }

    private static String[] row(StationReadout view, String key) {
        return view.lines.stream().filter(line -> line[0].equals(key)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing " + key));
    }

    @Test public void smelterDistinguishesFuelFromRemaindersAndWorkpieces() {
        StationReadout cold = readHeat(CRUCIBLE_FURNACE, false, false, 0);
        row(cold, "jade.firstworks.workshop.needs_fuel");
        assertFalse(cold.lines.stream().anyMatch(line -> line[0].endsWith(".empty")));
        slots.fuel = slots.create("coal", 8);
        StationReadout ready = readHeat(CRUCIBLE_FURNACE, false, false, 0);
        row(ready, "hint.firstworks.workshop.ignite");
        assertEquals("640", row(ready, "jade.firstworks.workshop.fuel_reserve")[1]);
        slots.burn = 100;
        slots.fuel = slots.create("minecraft:bucket", 1);
        StationReadout spent = readHeat(CRUCIBLE_FURNACE, false, false, 0);
        row(spent, "jade.firstworks.workshop.remainder");
        assertEquals("5", row(spent, "jade.firstworks.workshop.fuel_reserve")[1]);
        assertFalse(spent.lines.stream().anyMatch(line -> line[0].endsWith(".ignite")));
    }

    @Test public void jadeUsesPickupOrderAndSavedHeatEvenWhenReheatingIsBlocked() {
        slots.fuel = slots.create("coal", 2);
        StationReadout empty = readHeat(KILN, false, false, 0);
        assertEquals("160", row(empty, "jade.firstworks.workshop.fuel_reserve")[1]);
        row(empty, "hint.firstworks.workshop.ignite");
        slots.input = slots.create(HeatData.INGOT, 1);
        slots.heat(slots.input, 900, 10);
        StationReadout hot = readHeat(KILN, false, false, 0);
        assertEquals("temp@900.0", row(hot, "jade.firstworks.kiln.temperature")[1]);
        assertEquals("heat.firstworks.status.workable", row(hot, "jade.firstworks.kiln.item")[2]);
        assertFalse(hot.lines.stream().anyMatch(line -> line[0].endsWith("item_temperature")));
        row(hot, "jade.firstworks.heat_protection");
        StationReadout locked = readHeat(KILN, true, true, 0);
        row(locked, "heat.firstworks.locked");
        row(locked, "jade.firstworks.kiln.retrieve");
        row(locked, "jade.firstworks.workshop.protected");
        assertFalse(locked.lines.stream().anyMatch(line -> line[0].endsWith("kiln.temperature")));
        slots.mold = slots.create("example:dual", 1);
        StationReadout pickup = readHeat(STONE_ANVIL, false, false, 1);
        assertEquals("example:dual", row(pickup, "jade.firstworks.workshop.collect_next")[1]);
        row(pickup, "jade.firstworks.workshop.safe");
        assertFalse(pickup.lines.stream().anyMatch(line -> line[0].endsWith("heat_protection")));
    }

    @Test public void jadeAnvilShowsChoiceCountAndMarksTheCurrentStepAcrossRows() {
        slots.input = slots.create(HeatData.INGOT, 1);
        StationReadout view = readHeat(STONE_ANVIL, false, false, 3);
        assertTrue(view.lines.stream().anyMatch(r -> java.util.Arrays.equals(r, new String[]{
                "jade.firstworks.anvil.opening", "action.firstworks.flatten", "firstworks:copper_plate"})));
        assertTrue(view.lines.stream().anyMatch(r -> java.util.Arrays.equals(r, new String[]{
                "jade.firstworks.anvil.opening", "action.firstworks.draw", "firstworks:copper_fasteners"})));
        slots.input.steps = 1;
        view = readHeat(STONE_ANVIL, false, false, 1);
        assertEquals("=" + HeatData.PLATE_ACTIONS[1], row(view, "jade.firstworks.anvil.sequence")[2]);
        view.lines.clear();
        view.sequence(new String[]{"draw", "bend", "bend", "draw", "flatten", "draw"}, 4);
        assertArrayEquals(new String[]{"jade.firstworks.anvil.sequence", "+draw", "+bend", "+bend", "+draw"}, view.lines.get(0));
        assertArrayEquals(new String[]{"jade.firstworks.anvil.sequence", "=flatten", "-draw"}, view.lines.get(1));
    }
}
