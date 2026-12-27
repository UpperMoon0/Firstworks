package com.nstut.firstworks;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class WoodFamilyTest {
    private static Map<String, Object> oak() {
        Map<String, Object> values = new HashMap<>();
        values.put("planks", "oak_planks");
        values.put("slab", "pack:slab");
        values.put("log", "pack:log");
        return values;
    }

    @Test public void tagsExtendBothRegistriesAcrossPackFormats() {
        for (boolean modern : new boolean[]{false, true}) {
            Map<String, JsonObject> files = new HashMap<>();
            WoodFamily.tags(java.util.Arrays.asList("pack:smoked", "pack:decorative"), modern, files::put);
            assertEquals(4, files.size());
            for (String registry : new String[]{"block", "item"}) {
                for (String station : new String[]{"loom", "barrel"}) {
                    JsonObject json = files.get("tags/" + registry + (modern ? "/" : "s/") + station + "s");
                    assertFalse(json.get("replace").getAsBoolean());
                    assertEquals("pack:smoked_" + station, json.getAsJsonArray("values").get(0).getAsString());
                    assertEquals("pack:decorative_" + station, json.getAsJsonArray("values").get(1).getAsString());
                }
            }
        }
    }

    @Test public void defaultsAndRequiredInputs() {
        Map<String, Object> values = oak();
        WoodFamily wood = new WoodFamily("pack:smoked_oak", values);
        assertEquals("Smoked Oak", wood.label);
        assertEquals("minecraft:block/oak_planks", wood.wood);
        assertEquals("pack:block/log_top", wood.top);
        assertEquals(wood.side, wood.frame);
        values.put("logTexture", "minecraft:blocks/log_oak");
        assertEquals("minecraft:blocks/log_oak", new WoodFamily("pack:smoked_oak", values).frame);
        assertTrue(wood.recipes);
        values.put("recipes", false);
        assertFalse(new WoodFamily("pack:smoked_oak", values).recipes);
        for (String key : new String[]{"planks", "slab", "log"}) {
            Map<String, Object> missing = oak();
            missing.remove(key);
            assertThrows(IllegalArgumentException.class, () -> new WoodFamily("pack:x", missing));
        }
    }

    @Test public void customTexturesAndEveryShuttlePosition() {
        Map<String, Object> values = oak();
        values.put("strippedLogTexture", "pack:block/frame");
        values.put("logTopTexture", "pack:block/end");
        WoodFamily wood = new WoodFamily("pack:smoked", values);
        Map<String, JsonObject> models = new HashMap<>();
        wood.assets("pack:smoked_loom", true, true, models::put);
        assertEquals(36, models.get("blockstates/smoked_loom").getAsJsonObject("variants").entrySet().size());
        for (int i = 0; i <= 8; i++) {
            JsonObject model = models.get("models/block/smoked_loom" + (i == 0 ? "" : "_" + i));
            assertEquals("pack:block/frame", model.getAsJsonObject("textures").get("log").getAsString());
            assertEquals("firstworks:block/loom_frame_template", model.get("parent").getAsString());
        }
        assertTrue(models.containsKey("items/smoked_loom"));
        wood.assets("pack:smoked_barrel", false, false, models::put);
        assertFalse(models.containsKey("items/smoked_barrel"));
        assertEquals("pack:block/end", models.get("models/block/smoked_barrel_sealed")
                .getAsJsonObject("textures").get("log_top").getAsString());
    }

    @Test public void legacyUsesFourStepsAndNamespacedBlockReferences() {
        WoodFamily wood = new WoodFamily("pack:oak", oak());
        Map<String, JsonObject> files = new HashMap<>();
        wood.assets("pack:oak_loom", true, false, true, files::put);
        JsonObject states = files.get("blockstates/oak_loom").getAsJsonObject("variants");
        assertEquals(16, states.entrySet().size());
        assertEquals("pack:oak_loom_3", states.getAsJsonObject("facing=west,shuttle=3").get("model").getAsString());
        assertEquals("minecraft:blocks/wool_colored_white", files.get("models/block/oak_loom")
                .getAsJsonObject("textures").get("thread").getAsString());
        JsonObject pool = wood.loot("pack:oak_loom").getAsJsonArray("pools").get(0).getAsJsonObject();
        assertEquals("pack:oak_loom", pool.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("minecraft:survives_explosion",
                pool.getAsJsonArray("conditions").get(0).getAsJsonObject().get("condition").getAsString());
    }

    @Test public void customStripRequiresConfirmedTransition() {
        Map<String, Object> values = oak();
        values.put("log", "pack:rough_trunk");
        values.put("strippedLog", "pack:smooth_trunk");
        values.put("displayName", "Coastal Cedar");
        new WoodFamily("pack:cedar", values).register();
        assertEquals("Coastal Cedar", WoodFamily.barkName("pack:cedar"));
        assertEquals("Oak", WoodFamily.barkName(""));
        assertEquals("Dark Oak", WoodFamily.barkName("dark_oak"));
        assertEquals("Red Fir", WoodFamily.barkName("example:red_fir"));
        assertTrue(WoodFamily.canStrip("pack:rough_trunk"));
        assertFalse(WoodFamily.canStrip("pack:smooth_trunk"));
        assertNull(WoodFamily.bark("pack:rough_trunk", "pack:rough_trunk"));
        assertNull(WoodFamily.bark("pack:rough_trunk", "minecraft:air"));
        assertEquals("pack:cedar", WoodFamily.bark("pack:rough_trunk", "pack:smooth_trunk"));
        assertEquals("oak", WoodFamily.bark("minecraft:oak_log", "minecraft:stripped_oak_log"));
        assertEquals("pack:fir", WoodFamily.bark("pack:fir_log", "pack:stripped_fir_log"));
    }

    @Test public void shapedRecipeFormats() {
        WoodFamily wood = new WoodFamily("pack:smoked", oak());
        JsonObject barrel = wood.recipe("pack:smoked_barrel", false, false);
        assertEquals("SPS", barrel.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("pack:slab", barrel.getAsJsonObject("key").getAsJsonObject("S").get("item").getAsString());
        assertEquals("pack:smoked_barrel", barrel.getAsJsonObject("result").get("item").getAsString());
        JsonObject loom = wood.recipe("pack:smoked_loom", true, true);
        assertEquals("firstworks:primitive_bindings", barrel.getAsJsonObject("key").getAsJsonObject("R").get("tag").getAsString());
        assertEquals("firstworks:rope", loom.getAsJsonObject("key").get("R").getAsString());
        assertEquals("PRP", loom.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("minecraft:oak_planks", loom.getAsJsonObject("key").get("P").getAsString());
        assertEquals("pack:smoked_loom", loom.getAsJsonObject("result").get("id").getAsString());
    }
}
