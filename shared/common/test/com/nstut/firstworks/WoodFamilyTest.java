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

    @Test public void defaultsAndRequiredInputs() {
        Map<String, Object> values = oak();
        WoodFamily wood = new WoodFamily("pack:smoked_oak", values);
        assertEquals("Smoked Oak", wood.label);
        assertEquals("minecraft:block/oak_planks", wood.wood);
        assertEquals("pack:block/log_top", wood.top);
        assertEquals(wood.side, wood.frame);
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
            assertEquals("firstworks:block/loom_frame_" + i, model.get("parent").getAsString());
        }
        assertTrue(models.containsKey("items/smoked_loom"));
        wood.assets("pack:smoked_barrel", false, false, models::put);
        assertFalse(models.containsKey("items/smoked_barrel"));
        assertEquals("pack:block/end", models.get("models/block/smoked_barrel_sealed")
                .getAsJsonObject("textures").get("log_top").getAsString());
    }

    @Test public void customStripRequiresConfirmedTransition() {
        Map<String, Object> values = oak();
        values.put("log", "pack:rough_trunk");
        values.put("strippedLog", "pack:smooth_trunk");
        new WoodFamily("pack:cedar", values).register();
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
        assertEquals("P P", loom.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("minecraft:oak_planks", loom.getAsJsonObject("key").get("P").getAsString());
        assertEquals("pack:smoked_loom", loom.getAsJsonObject("result").get("id").getAsString());
    }
}
