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
    @Test public void barrelPreviewsCycleBarkAndLinkEveryFleeceColorWithCorrectCounts() {
        ProcessDisplay.Variant<String> sample = (id, appearance, size, patch) -> id + "/" + appearance + "/" + size;
        String wash = "{'type':'firstworks:barrel_processing','ingredient':{'item':'firstworks:raw_fleece'},"
                + "'input_count':2,'fluid':'minecraft:water','fluid_amount':500,"
                + "'result':{'id':'firstworks:clean_wool','count':3}}";
        ProcessDisplay fleece = new ProcessDisplay(ProcessSpec.bundled(wash), WorkshopCraft.RAW);
        assertTrue(fleece.washingFleece());
        java.util.List<String> inputs = fleece.choices(false, "plain", sample);
        java.util.List<String> outputs = fleece.choices(true, "plain", sample);
        assertEquals(16, inputs.size());
        assertEquals(16, outputs.size());
        for (int i = 0; i < 16; i++) {
            assertEquals("firstworks:raw_fleece/" + Integer.toHexString(i) + "/2", inputs.get(i));
            assertEquals("firstworks:clean_wool/" + Integer.toHexString(i) + "/3", outputs.get(i));
        }
        ProcessDisplay bark = new ProcessDisplay(ProcessSpec.bundled(wash.replace("raw_fleece", "tree_bark")
                .replace("clean_wool", "resin")), "firstworks:tree_bark");
        assertFalse(bark.washingFleece());
        java.util.List<String> woods = bark.choices(false, "plain", sample);
        assertEquals(11, new HashSet<>(woods).size());
        assertTrue(woods.contains("firstworks:tree_bark/birch/2"));
        assertEquals(Arrays.asList("resin"), bark.choices(true, "resin", sample));

        ProcessDisplay constrained = new ProcessDisplay(ProcessSpec.bundled(wash.replace(
                "{'item':'firstworks:raw_fleece'}",
                "{'type':'neoforge:components','items':'firstworks:raw_fleece','components':{}}")), WorkshopCraft.RAW);
        assertFalse(constrained.washingFleece());
        assertEquals(Arrays.asList("specific"), constrained.choices(false, "specific", sample));
    }

    @Test public void registeredStationLinksIncludeCustomFamiliesOnlyInTheirOwnCategory() {
        java.util.List<Object> blocks = java.util.Arrays.asList("pack:barrel", "firstworks:barrel", 12, 0.0);
        java.util.Set<String> barrels = ProcessDisplay.registeredCatalysts("barrel", blocks,
                String.class, Integer.class, Object::toString);
        assertEquals(12, barrels.size());
        assertTrue(barrels.contains("pack:barrel"));
        assertFalse(barrels.contains("12"));
        assertTrue(ProcessDisplay.registeredCatalysts("loom", blocks, String.class, Integer.class,
                Object::toString).contains("12"));
    }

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

    @Test public void catalystExclusionChecksTheActualStack() {
        ProcessIngredient filter = new ProcessIngredient(new Gson().fromJson(
                "{type:'neoforge:difference',base:{item:'minecraft:stick'},subtracted:{type:'neoforge:components',"
                + "items:'minecraft:stick',components:{'minecraft:custom_name':'Excluded'}}}", JsonObject.class));
        ManualRecipe recipe = new ManualRecipe("stone_anvil", "minecraft:gold_ingot", 1, "example:out", 1, 0, 1);
        recipe.catalyst = filter.first;
        recipe.catalystTag = true;
        recipe.catalystMatches = (id, test) -> filter.matches(id, (tag, key) -> false, test);
        assertTrue(recipe.acceptsCatalyst("minecraft:stick", 1, condition -> false));
        assertFalse(recipe.acceptsCatalyst("minecraft:stick", 1, condition -> true));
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
        spec.manual.catalystMatches = (key, test) -> "minecraft:stick".equals(key);
        assertFalse(spec.manual.acceptsCatalyst("minecraft:stick", 1));
        assertFalse(spec.manual.acceptsCatalyst("minecraft:brick", 2));
        assertTrue(spec.manual.acceptsCatalyst("minecraft:stick", 2));
        ProcessDisplay row = new ProcessDisplay(spec, spec.ingredient, "minecraft:stick");
        assertEquals(2, row.extraCount);
        assertEquals("minecraft:stick", row.extra);
        assertFalse(row.reusable);
        data.addProperty("consume_catalyst", false);
        ProcessSpec reusable = new ProcessSpec("workshop_processing", data);
        assertTrue(new ProcessDisplay(reusable, reusable.ingredient, "minecraft:stick").reusable);
        data.remove("catalyst");
        assertThrows(com.google.gson.JsonParseException.class, () -> new ProcessSpec("workshop_processing", data));
    }

    @Test public void ingredientPagesUseTheConfiguredMoundSizeTimeAndYield() throws Exception {
        JsonObject lang;
        try (Reader reader = Files.newBufferedReader(Paths.get("../src/main/resources/assets/firstworks/lang/en_us.json"))) {
            lang = new Gson().fromJson(reader, JsonObject.class);
        }
        java.util.Properties settings = new java.util.Properties();
        settings.setProperty("charcoalMinLogs", "5");
        settings.setProperty("charcoalMaxLogs", "24");
        settings.setProperty("charcoalSealWindow", "500");
        settings.setProperty("charcoalCarbonizeDuration", "2500");
        settings.setProperty("charcoalNormalYield", "0.825");
        settings.setProperty("charcoalBreachedYield", "0.14");
        Set<String> pages = new HashSet<>();
        ProcessDisplay.pages(new PortSettings(settings), (id, key, args) -> {
            assertTrue(pages.add(id));
            assertTrue(key, lang.has(key));
            if (id.equals("minecraft:charcoal") || id.equals("firstworks:charcoal_pile")) {
                assertEquals("jei.firstworks.charcoal_mound.info", key);
                assertArrayEquals(new Object[]{5, 24, 25, "2m 5s", 83, 14}, args);
            } else assertEquals(0, args.length);
        });
        assertEquals(new HashSet<>(Arrays.asList("firstworks:primitive_tongs", "firstworks:copper_tongs", "firstworks:resin", "firstworks:resin_tap", "firstworks:raw_ochre",
                "firstworks:tree_bark", "firstworks:plant_fibre", "firstworks:raw_fleece", "firstworks:kiln",
                "firstworks:crucible_furnace", "firstworks:crucible", "firstworks:cast_copper_billet",
                "firstworks:bellows", "firstworks:tuyere", "firstworks:casting_mold",
                "firstworks:casting_channel", "firstworks:pouring_spout",
                "minecraft:charcoal", "firstworks:charcoal_pile")), pages);
    }

    @Test public void kilnHasNoCraftedOutputAndUsesConfiguredHeatAndTime() {
        java.util.Properties settings = new java.util.Properties();
        settings.setProperty("heatTemperatureUnit", "FAHRENHEIT");
        settings.setProperty("kilnHeatingTicks", "45");
        ProcessDisplay kiln = new ProcessDisplay("firstworks:copper_ingot", new PortSettings(settings),
                (key, args) -> key + Arrays.toString(args));
        assertTrue(Arrays.asList(ProcessDisplay.categories()).contains(kiln.station));
        assertArrayEquals(new String[]{"kiln"}, ProcessDisplay.catalysts(kiln.station));
        assertEquals(1, kiln.count);
        assertNull(kiln.output);
        assertEquals("jei.firstworks.kiln.maximum[2012\u00b0F]", kiln.detail);
        assertEquals("jei.firstworks.kiln.heat_time[68\u00b0F, 2.25]", kiln.instruction);
    }

    @Test public void workshopSlotsFollowActiveToolAndFuelPredicates() {
        ProcessDisplay.Requirement fuel = ProcessDisplay.Requirement.FUEL;
        ProcessDisplay.Requirement igniter = ProcessDisplay.Requirement.IGNITER;
        ProcessDisplay.Requirement bellows = ProcessDisplay.Requirement.BELLOWS;
        ProcessDisplay.Requirement hammer = ProcessDisplay.Requirement.HAMMER;
        ProcessDisplay.Tools<String> tools = new ProcessDisplay.Tools<>("bellows",
                Arrays.asList("fuel", "lighter", "mallet", "other"), "fuel"::equals, "lighter"::equals, "mallet"::equals);
        assertEquals(Arrays.asList("fuel"), tools.choices.get(fuel));
        assertEquals(Arrays.asList("lighter"), tools.choices.get(igniter));
        assertEquals(Arrays.asList("mallet"), tools.choices.get(hammer));
        assertEquals(Arrays.asList("bellows"), tools.choices.get(bellows));
        assertArrayEquals(new Object[]{fuel, igniter}, ProcessDisplay.requirements(ProcessDisplay.KILN));
        assertArrayEquals(new Object[]{fuel, bellows, igniter}, ProcessDisplay.requirements("crucible_furnace"));
        assertArrayEquals(new Object[]{hammer}, ProcessDisplay.requirements("stone_anvil"));
        assertEquals(0, ProcessDisplay.requirements("pottery_wheel").length);
        assertEquals("jei.firstworks.workshop.not_consumed", hammer.tooltip());
        assertEquals("jei.firstworks.workshop.igniter", igniter.tooltip());
        assertEquals("jei.firstworks.workshop.bellows", bellows.tooltip());
        assertEquals("jei.firstworks.workshop.fuel", fuel.tooltip());
    }

    @Test public void coolingShowsPreciseThresholdsAndOnlyIndexesActualOutputs() throws Exception {
        JsonObject data;
        try (Reader reader = Files.newBufferedReader(Paths.get(
                "../src/test/resources/data/firstworks/recipe/gametest_cooling_lock.json"))) {
            data = new Gson().fromJson(reader, JsonObject.class);
        }
        data.addProperty("minimum_entry_temperature", 900.05);
        data.addProperty("completion_temperature", 900.01);
        data.addProperty("marker", "test:finished");
        data.addProperty("excluded_marker", "test:invalid");
        ProcessDisplay display = new ProcessDisplay(new ProcessSpec("cooling_treatment", data), "minecraft:copper_ingot");
        assertFalse(display.itemOutput());
        ProcessDisplay.Text text = (key, args) -> key + Arrays.toString(args);
        assertEquals(Arrays.asList("firstworks:water"), display.hover(text, 55, 10));
        assertTrue(display.hover(text, 10, 10).isEmpty());
        assertEquals(Arrays.asList("\u00a74jei.firstworks.cooling.lock[]", "jei.firstworks.cooling.keep[]",
                "jei.firstworks.cooling.marker[test:finished]", "jei.firstworks.cooling.exclude[test:invalid]",
                "jei.firstworks.cooling.preserve[]"), display.effects(text));
        assertEquals("1652.09\u00b0F", ProcessDisplay.threshold(900.05, HeatReadout.Unit.FAHRENHEIT));
        assertEquals("1173.16K", ProcessDisplay.threshold(900.01, HeatReadout.Unit.KELVIN));
        java.util.List<String> lines = new java.util.ArrayList<>();
        display.draw(text, String::length, (line, x, y) -> lines.add(line), (x, y, right, bottom, color) -> {
            assertTrue(right > x && bottom > y);
            if (y < 27) assertTrue(x >= 30 && right <= 39 && y >= 8 && bottom <= 17);
            else assertTrue(x >= 3 && right <= 12 && bottom <= 60);
        });
        assertEquals(display.effects(text), display.hover(text, 32, 55));
        assertEquals("jei.firstworks.cooling.entry[900.05\u00b0C]", lines.get(1));
        assertEquals("jei.firstworks.cooling.finish[900.01\u00b0C]", lines.get(2));
    }

    @Test public void wheelKeepsPlacementOnHover() throws Exception {
        try (Reader reader = Files.newBufferedReader(Paths.get(
                "../src/main/resources/data/firstworks/recipe/wheel_tuyere.json"))) {
            ProcessDisplay wheel = new ProcessDisplay(new ProcessSpec("workshop_processing",
                    new Gson().fromJson(reader, JsonObject.class)), "firstworks:refractory_clay");
            ProcessDisplay.Text text = (key, args) -> key;
            assertTrue(wheel.hover(text, 10, 5).isEmpty());
            assertEquals(Arrays.asList("jade.firstworks.workshop.batch"), wheel.hover(text, 10, 32));
            assertEquals(44, ProcessDisplay.height(wheel.station));
        }
    }

    @Test public void longForgeSequencesStayAvailableOnHover() throws Exception {
        JsonObject data;
        try (Reader reader = Files.newBufferedReader(Paths.get(
                "../src/main/resources/data/firstworks/recipe/copper_fasteners.json"))) {
            data = new Gson().fromJson(reader, JsonObject.class);
        }
        data.getAsJsonObject("forge").getAsJsonArray("actions").add("bend");
        data.getAsJsonObject("forge").getAsJsonArray("actions").add("draw");
        ProcessDisplay display = new ProcessDisplay(new ProcessSpec("workshop_processing", data), "minecraft:copper_ingot");
        ProcessDisplay.Text text = (key, args) -> key.substring(key.lastIndexOf('.') + 1);
        assertTrue(display.hover(text, 10, 5).isEmpty());
        assertEquals(Arrays.asList("1. flatten > 2. draw > 3. bend > 4. bend", "5. draw"), display.hover(text, 10, 55));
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
        assertEquals(31, count);
        Set<String> bundled = new HashSet<>(Arrays.asList(ProcessDisplay.STATIONS));
        assertTrue(bundled.remove("crucible_furnace")); // remains available to custom workshop recipes
        assertEquals(bundled, stations);
        assertEquals(11, ProcessDisplay.catalysts("barrel").length);
        assertEquals(11, ProcessDisplay.catalysts("loom").length);
    }
}
