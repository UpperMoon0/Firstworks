package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class CoolingRuleTest {
    private static JsonObject data(String name) throws Exception {
        try (Reader reader = Files.newBufferedReader(Paths.get("../src/test/resources/data/firstworks/recipe",
                "gametest_cooling_" + name + ".json"))) {
            return new Gson().fromJson(reader, JsonObject.class);
        }
    }

    private static CoolingRule rule(String name) throws Exception {
        ProcessSpec spec = new ProcessSpec("cooling_treatment", data(name));
        spec.identify("test:" + name);
        return spec.cooling;
    }

    @Test public void convertsPortableComponentsWithoutInjectingProgress() {
        JsonObject values = new Gson().fromJson("{'minecraft:custom_name':'Tempered','minecraft:lore':['Forged'],"
                + "'minecraft:damage':2,'minecraft:unbreakable':{},"
                + "'minecraft:custom_data':{'FirstworksWorked':5,'batch':42}}", JsonObject.class);
        CoolingPatch patch = new CoolingPatch(values);
        assertEquals(2, patch.damage);
        for (boolean legacy : new boolean[]{true, false}) {
            JsonObject tag = new Gson().fromJson(patch.nbt(legacy), JsonObject.class);
            assertFalse(tag.has("FirstworksWorked"));
            assertEquals(42, tag.get("batch").getAsInt());
            assertTrue(tag.get("Unbreakable").getAsBoolean());
            JsonObject display = tag.getAsJsonObject("display");
            assertEquals(legacy ? "Tempered" : "\"Tempered\"", display.get("Name").getAsString());
            assertEquals(legacy ? "Forged" : "\"Forged\"", display.getAsJsonArray("Lore").get(0).getAsString());
        }
        values.addProperty("minecraft:custom_model_data", 42);
        assertThrows(JsonParseException.class, () -> new CoolingPatch(values).nbt(true));
        values.addProperty("unknown:component", true);
        assertThrows(JsonParseException.class, () -> new CoolingPatch(values));
    }

    @Test public void viewerIncludesLockOnlyAndChangingTreatments() throws Exception {
        assertTrue(Arrays.asList(ProcessDisplay.categories()).contains("cooling_treatment"));
        assertArrayEquals(new String[]{"primitive_tongs"}, ProcessDisplay.catalysts("cooling_treatment"));
        ProcessDisplay lock = new ProcessDisplay(new ProcessSpec("cooling_treatment", data("lock")), "minecraft:copper_ingot");
        assertEquals(lock.input, lock.output);
        assertEquals(lock.count, lock.yieldCount);
        assertTrue(lock.instruction.contains("locked"));
        ProcessDisplay batch = new ProcessDisplay(new ProcessSpec("cooling_treatment", data("retain")), "minecraft:prismarine_shard");
        assertEquals(2, batch.count);
        assertEquals(2, batch.yieldCount);
        assertTrue(batch.detail.contains("899"));
    }

    @Test public void quenchEffectsAreBoundedPerWorldAndBlock() {
        QuenchEffects effects = new QuenchEffects();
        Object level = new Object();
        CoolingProfiles profiles = new CoolingProfiles();
        assertFalse(effects.emit(level, 0, 0, water, 110, 100));
        assertFalse(effects.emit(level, 0, 0, profiles.medium(CoolingProfiles.AIR), 500, 499));
        assertFalse(QuenchEffects.bubbles(profiles.medium(CoolingProfiles.ICE)));
        assertTrue(QuenchEffects.bubbles(water));
        for (int i = 0; i < 4096; i++) assertTrue(effects.emit(level, i, 0, water, 500, 497));
        assertFalse(effects.emit(level, 4096, 0, water, 500, 497));
        assertTrue(effects.emit(new Object(), 0, 0, water, 500, 497));
        assertFalse(effects.emit(level, 0, 19, water, 500, 497));
        assertTrue(effects.emit(level, 0, 20, water, 500, 497));
        assertTrue(effects.emit(level, 4096, 41, water, 500, 497));
    }

    private final CoolingProfiles.Profile water = new CoolingProfiles().medium(CoolingProfiles.WATER);
    private final CoolingProfiles.Profile air = new CoolingProfiles().medium(CoolingProfiles.AIR);

    @Test public void stableSelectionSurvivesMediumChangesAndCompletesOnce() throws Exception {
        CoolingRule best = rule("priority_a");
        java.util.List<CoolingRule> choices = Arrays.asList(rule("priority_z"), rule("priority_low"), best);
        CoolingRule.State state = new CoolingRule.State();
        assertNull(state.advance(choices, water, 900, 897, r -> true));
        assertEquals(best.id, state.recipe);
        assertSame(best, state.advance(choices, air, 801, 800, r -> true));
        assertNull(state.advance(choices, water, 800, 20, r -> true));
        assertEquals(2, best.resultCount(4, null));
        assertEquals(0, best.resultCount(3, null));
    }

    @Test public void missingRecipeCannotRedirectFinishedTreatment() throws Exception {
        CoolingRule.State state = new CoolingRule.State();
        state.advance(Collections.singletonList(rule("priority_a")), water, 900, 890, r -> true);
        assertNull(state.advance(Collections.singletonList(rule("priority_z")), water, 801, 799, r -> true));
        assertTrue(state.finished);
        assertNull(state.advance(Collections.singletonList(rule("priority_a")), water, 799, 700, r -> true));
    }

    @Test public void endpointsAlternativesAndExcludedMarkersAreEnforced() throws Exception {
        CoolingRule multi = rule("station_limit");
        assertTrue(multi.accepts("firstworks:casting_mold", (tag, item) -> false));
        assertTrue(multi.accepts("firstworks:annealed_copper_billet", (tag, item) -> false));
        JsonObject json = data("priority_a");
        json.addProperty("excluded_marker", "quenched");
        CoolingRule rule = new CoolingRule(json);
        rule.id = "test:rule";
        assertEquals(0, rule.resultCount(2, "quenched"));
        CoolingRule.State state = new CoolingRule.State();
        state.advance(Collections.singletonList(rule),
                new CoolingProfiles.Profile("firstworks:water", "minecraft:water", 10, 810, 1), 900, 820, r -> true);
        assertEquals("", state.recipe);
        json.addProperty("completion_temperature", 900);
        assertThrows(JsonParseException.class, () -> new CoolingRule(json));
    }
}
