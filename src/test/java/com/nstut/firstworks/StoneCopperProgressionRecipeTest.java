package com.nstut.firstworks;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StoneCopperProgressionRecipeTest {
    private static String resource(String path) throws Exception {
        return Files.readString(Path.of("src/main/resources", path));
    }

    @Test
    public void vanillaCopperIngotsMakeFastenersAndRetainedTools() throws Exception {
        String fasteners = resource("data/firstworks/recipe/copper_fasteners.json");
        assertTrue(fasteners.contains("firstworks:copper_plate"));
        assertTrue(resource("data/firstworks/recipe/copper_plate.json").contains("minecraft:copper_ingot"));

        for (String tool : new String[]{"copper_spindle", "copper_hammer", "copper_shears"}) {
            String recipe = resource("data/firstworks/recipe/" + tool + ".json");
            assertTrue(recipe.contains("minecraft:copper_ingot") && recipe.contains("firstworks:" + tool));
            assertTrue(recipe.contains("firstworks:copper_fasteners"));
            assertTrue(tool.equals("copper_hammer") == recipe.contains("firstworks:hafting_compound"));
        }

        String knife = resource("data/firstworks/recipe/copper_knife.json");
        assertTrue(knife.contains("minecraft:copper_ingot"));
        assertTrue(knife.contains("firstworks:hafting_compound"));
    }

    @Test
    public void bothHingedToolsRequireOneFastener() throws Exception {
        for (String tool : new String[]{"copper_tongs", "copper_shears"}) {
            var recipe = com.google.gson.JsonParser.parseString(resource("data/firstworks/recipe/" + tool + ".json")).getAsJsonObject();
            var keys = recipe.getAsJsonObject("key");
            assertTrue(keys.getAsJsonObject("F").get("item").getAsString().equals("firstworks:copper_fasteners"));
            org.junit.jupiter.api.Assertions.assertEquals(1, recipe.getAsJsonArray("pattern").toString()
                    .chars().filter(c -> c == 'F').count());
        }
    }

    @Test
    public void backportedCopperEquipmentUsesCopperAndHasMatchingModels() throws Exception {
        for (String part : new String[]{"pickaxe", "axe", "shovel", "hoe", "sword", "helmet", "chestplate", "leggings", "boots"}) {
            String id = "copper_" + part;
            String spec = resource("data/firstworks/recipe/" + id + ".json");
            boolean armor = java.util.Set.of("helmet", "chestplate", "leggings", "boots").contains(part);
            assertTrue(spec.contains(armor ? "firstworks:copper_plate" : "minecraft:copper_ingot"));
            assertTrue(spec.contains("firstworks:copper_fasteners") && spec.contains("firstworks:" + id));
            assertTrue(armor != spec.contains("firstworks:hafting_compound"));
            assertTrue(resource("assets/firstworks/models/item/" + id + ".json").contains("firstworks:item/" + id));
        }
        assertFalse(Files.exists(Path.of("src/main/resources/data/firstworks/recipe/copper_bucket.json")));
    }

    @Test
    public void firstCopperWorksBeforeAirflow() throws Exception {
        assertFalse(Files.exists(Path.of("src/main/resources/data/firstworks/recipe/furnace_cast_copper.json")));
        String smelter = resource("data/firstworks/recipe/crucible_furnace.json");
        assertTrue(smelter.contains("firstworks:refractory_brick"));
        assertFalse(smelter.contains("firstworks:tuyere") || smelter.contains("copper_fasteners"));
        assertTrue(Foundry.SMELT <= 800 && Foundry.MELT > 800 && Foundry.MELT <= 1150);

        String annealing = resource("data/firstworks/recipe/smelt_anneal_copper.json");
        assertTrue(annealing.contains("firstworks:cast_copper_billet"));
        assertTrue(annealing.contains("firstworks:annealed_copper_billet"));

        String working = resource("data/firstworks/recipe/anvil_work_copper.json");
        assertTrue(working.contains("firstworks:annealed_copper_billet"));
        assertTrue(working.contains("minecraft:copper_ingot"));
    }

    @Test
    public void potteryWheelFormsHaveDistinctInWorldBatchSelectors() throws Exception {
        assertTrue(resource("data/firstworks/recipe/wheel_tuyere.json").contains("\"input_count\": 1"));
        assertTrue(resource("data/firstworks/recipe/wheel_casting_mold.json").contains("\"input_count\": 2"));
        assertTrue(resource("data/firstworks/recipe/wheel_crucible.json").contains("\"input_count\": 3"));
    }

    @Test
    public void removedUpgradesAreNotShipped() throws Exception {
        for (String id : new String[]{"rotary_quern", "copper_loom", "copper_wire", "copper_hand_spindle"}) {
            assertFalse(Files.exists(Path.of("src/main/resources/data/firstworks/recipe", id + ".json")));
            assertFalse(resource("data/firstworks/tags/item/looms.json").contains("firstworks:" + id));
        }
    }

    @Test
    public void stoneCompletionAndAdvancedCeramicsRemainReachable() throws Exception {
        assertTrue(resource("data/firstworks/tags/block/resin_trees.json").contains("minecraft:spruce_logs"));
        assertTrue(resource("data/firstworks/tags/item/strong_bindings.json").contains("firstworks:hafting_compound"));
        assertTrue(resource("data/firstworks/recipe/hafting_compound.json").contains("firstworks:resin"));
        assertTrue(resource("data/firstworks/recipe/quern_grog.json").contains("minecraft:brick"));
        assertTrue(resource("data/firstworks/recipe/smelt_crucible.json").contains("firstworks:unfired_crucible"));
        assertTrue(resource("data/firstworks/recipe/heavy_leather.json").contains("firstworks:tannin_solution"));
    }

    @Test
    public void bellowsRequiresFastenersAfterFirstCopper() throws Exception {
        String bellows = resource("data/firstworks/recipe/bellows.json");
        assertTrue(bellows.contains("firstworks:heavy_leather"));
        assertTrue(bellows.contains("firstworks:rope"));
        assertTrue(bellows.contains("firstworks:copper_fasteners"));
    }
    @Test
    public void hammerHasAHandleAndMortarUnlocksCopperBeforeQuern() throws Exception {
        var hammer = com.google.gson.JsonParser.parseString(resource("data/firstworks/recipe/stone_hammer.json")).getAsJsonObject();
        assertTrue(hammer.getAsJsonObject("key").getAsJsonObject("H").get("item").getAsString().equals("minecraft:stick"));
        assertTrue(hammer.getAsJsonArray("pattern").get(2).getAsString().contains("H"));
        String quern = resource("data/firstworks/recipe/quern.json");
        assertTrue(quern.contains("firstworks:copper_fasteners"));
        var mortar = com.google.gson.JsonParser.parseString(resource("data/firstworks/recipe/grind_grog.json")).getAsJsonObject();
        var grinding = com.google.gson.JsonParser.parseString(resource("data/firstworks/recipe/quern_grog.json")).getAsJsonObject();
        assertTrue(mortar.get("type").getAsString().equals("firstworks:mortar_grinding"));
        for (var recipe : java.util.List.of(mortar, grinding)) {
            assertTrue(recipe.getAsJsonObject("ingredient").get("item").getAsString().equals("minecraft:brick"));
            assertTrue(recipe.get("input_count").getAsInt() == 1);
            assertTrue(recipe.getAsJsonObject("result").get("id").getAsString().equals("firstworks:grog"));
        }
        assertTrue(mortar.getAsJsonObject("result").get("count").getAsInt() == 1);
        assertTrue(grinding.getAsJsonObject("result").get("count").getAsInt() == 2);
    }

}
