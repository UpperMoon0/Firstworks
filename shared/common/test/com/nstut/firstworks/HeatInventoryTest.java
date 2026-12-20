package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.nstut.firstworks.HeatInventory.Station.*;

public class HeatInventoryTest {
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
        view.bellows(null);
        view.bellows(slots);
        slots.boost = 21;
        view.bellows(slots);
        assertArrayEquals(new String[]{"jade.firstworks.bellows.disconnected"}, view.lines.get(0));
        assertArrayEquals(new String[]{"jade.firstworks.bellows.connected"}, view.lines.get(1));
        assertArrayEquals(new String[]{"jade.firstworks.bellows.air_reserve", "0"}, view.lines.get(2));
        assertArrayEquals(new String[]{"jade.firstworks.bellows.air_reserve", "2"}, view.lines.get(4));
    }

    static final class Stack {
        String item;
        int count, steps, maximum;
        double degrees;
        long time;

        Stack(String item, int count) {
            this.item = item;
            this.count = count;
        }
    }

    private final HeatInventory<Stack> slots = new HeatInventory<Stack>(new Stack("", 0)) {
        @Override boolean catalyst(String station, String item) {
            return item.equals("example:dual") || super.catalyst(station, item);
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
        double heat(Stack stack, long now) { return cooled(stack.degrees, stack.time, now, maximum(stack)); }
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
        void remember(Stack stack, ManualRecipe recipe, int steps) { stack.steps = steps; }
        void eraseHeat(Stack stack) { stack.degrees = 20; }
    };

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
        assertFalse(slots.blow(0));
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
        assertEquals(0, slots.burn);
    }

    @Test public void bellowsDecayPausesCastingAndRemovalResetsWork() {
        slots.input = new Stack(HeatData.RAW, 6);
        slots.mold = new Stack("firstworks:casting_mold", 1);
        slots.burn = 3200;
        for (int i = 0; i < 800; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(800, slots.temperature, 0);
        assertEquals(0, slots.progress);
        assertTrue(slots.blow(800));
        assertFalse(slots.blow(801));
        for (int i = 800; i < 1084; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(0, slots.progress);
        slots.tick(CRUCIBLE_FURNACE, 1084);
        assertEquals(1, slots.progress);
        slots.boost = 1;
        slots.tick(CRUCIBLE_FURNACE, 1085);
        assertEquals(800, slots.temperature, 0);
        assertEquals(1, slots.progress);
        assertTrue(slots.blow(1086));
        for (int i = 1086; i < 1609; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(3, slots.input.count);
        assertEquals("firstworks:cast_copper_billet", slots.output.item);
        for (int i = 1609; i < 1860; i++) slots.tick(CRUCIBLE_FURNACE, i);
        assertEquals(3, slots.input.count);
        assertEquals(1, slots.take().count);
        assertTrue(slots.blow(1860));
        for (int i = 1860; i < 2180; i++) slots.tick(CRUCIBLE_FURNACE, i);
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
        assertTrue(slots.strike("bend", 4605));
        assertEquals("firstworks:copper_fasteners", slots.output.item);
        assertEquals(8, slots.output.count);
        assertEquals(1098.2, slots.heat(slots.output, 4605), 0.001);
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
}
