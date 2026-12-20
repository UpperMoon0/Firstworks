package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProcessDisplayTest {
    @Test public void forgeWindowsHonorDefaultsColdWorkingAndBounds() throws Exception {
        JsonObject data;
        try (Reader reader = Files.newBufferedReader(Paths.get("../src/main/resources/data/firstworks/recipe/copper_fasteners.json"))) {
            data = new Gson().fromJson(reader, JsonObject.class);
        }
        JsonObject forge = data.getAsJsonObject("forge");
        forge.remove("heat_ticks");
        forge.remove("minimum_temperature");
        ManualRecipe defaults = new ProcessSpec("workshop_processing", data).manual;
        assertEquals(3600, defaults.heatTicks);
        assertEquals(500, defaults.minimum);
        forge.addProperty("heat_ticks", 0);
        ProcessSpec cold = new ProcessSpec("workshop_processing", data);
        assertEquals(0, cold.manual.heatTicks);
        assertEquals("Cold forging", new ProcessDisplay(cold, cold.ingredient).detail);
        forge.addProperty("heat_ticks", 72000);
        forge.addProperty("minimum_temperature", 0);
        assertEquals(72000, new ProcessSpec("workshop_processing", data).manual.heatTicks);
        for (int invalid : new int[]{-1, 72001}) {
            forge.addProperty("heat_ticks", invalid);
            assertThrows(com.google.gson.JsonParseException.class, () -> new ProcessSpec("workshop_processing", data));
        }
        forge.addProperty("heat_ticks", 1200);
        forge.addProperty("minimum_temperature", 5001);
        assertThrows(com.google.gson.JsonParseException.class, () -> new ProcessSpec("workshop_processing", data));
    }

    @Test public void storedWindowControlsBothInventoryAndFluidCooling() {
        assertEquals(560, HeatInventory.cooled(1100, 40, 100, 1100, 120), .0001);
        assertEquals(20, HeatInventory.cooled(1100, 40, 160, 1100, 120), .0001);
        assertEquals(1010, Exposure.cool(1100, 10, 1100, 120), .0001);
        assertEquals(1099.7, HeatInventory.cooled(1100, 40, 41, 1100, 0), .0001);
        assertEquals(1099.7, HeatInventory.cooled(1100, 40, 41, 1100, 72001), .0001);
    }

    @Test public void catalystsRequireIdentityAndCountAndRenderTheResolvedItem() throws Exception {
        JsonObject data;
        try (Reader reader = Files.newBufferedReader(Paths.get(
                "../src/test/resources/data/firstworks/recipe/gametest_required_catalyst.json"))) {
            data = new Gson().fromJson(reader, JsonObject.class);
        }
        data.addProperty("catalyst_count", 2);
        data.addProperty("consume_catalyst", true);
        JsonObject catalyst = data.getAsJsonObject("catalyst");
        catalyst.addProperty("tag", "pack:tools");
        assertThrows(com.google.gson.JsonParseException.class, () -> new ProcessSpec("workshop_processing", data));
        catalyst.remove("item");
        ProcessSpec spec = new ProcessSpec("workshop_processing", data);
        spec.manual.catalystMatches = "minecraft:stick"::equals;
        assertFalse(spec.manual.acceptsCatalyst("minecraft:stick", 1));
        assertFalse(spec.manual.acceptsCatalyst("minecraft:brick", 2));
        assertTrue(spec.manual.acceptsCatalyst("minecraft:stick", 2));
        ProcessDisplay row = new ProcessDisplay(spec, spec.ingredient, "minecraft:stick");
        assertEquals(2, row.extraCount);
        assertEquals("minecraft:stick", row.extra);
        data.remove("catalyst");
        assertThrows(com.google.gson.JsonParseException.class, () -> new ProcessSpec("workshop_processing", data));
    }

    @Test public void everyReferenceProcessHasAStationAndOutput() throws Exception {
        Gson gson = new Gson();
        Set<String> stations = new HashSet<>();
        int count = 0;
        Path folder = Paths.get("../src/main/resources/data/firstworks/recipe");
        try (java.nio.file.DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path file : files) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    JsonObject recipe = gson.fromJson(reader, JsonObject.class);
                    String type = recipe.get("type").getAsString();
                    if (!type.startsWith("firstworks:")) continue;
                    String kind = type.substring("firstworks:".length());
                    if (!Arrays.asList(ProcessSpec.TYPES).contains(kind)) continue;
                    ProcessSpec spec = new ProcessSpec(kind, recipe);
                    ProcessDisplay row = new ProcessDisplay(spec, spec.ingredient);
                    stations.add(row.station);
                    assertTrue(row.count > 0 && row.yieldCount > 0);
                    assertFalse(row.output.isEmpty());
                    assertFalse(row.detail.isEmpty());
                    if (row.station.equals("crucible_furnace")) {
                        assertEquals("firstworks:casting_mold", row.extra);
                        assertTrue(row.instruction.contains("1085"));
                    }
                    count++;
                }
            }
        }
        assertEquals(26, count);
        assertEquals(new HashSet<>(Arrays.asList(ProcessDisplay.STATIONS)), stations);
        assertEquals(11, ProcessDisplay.catalysts("barrel").length);
        assertEquals(11, ProcessDisplay.catalysts("loom").length);
    }
}
