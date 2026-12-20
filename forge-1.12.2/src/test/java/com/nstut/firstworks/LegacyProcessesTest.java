package com.nstut.firstworks;

import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class LegacyProcessesTest {
    @Rule public TemporaryFolder config = new TemporaryFolder();

    @Test public void usesIndexedRecipesAndVersionSpecificItems() {
        LegacyProcesses recipes = new LegacyProcesses(null);
        assertEquals(1200, recipes.barrel("firstworks:plant_fibre").ticks);
        assertEquals(3, recipes.select("crucible_furnace", "firstworks:raw_copper", 3).required);
        assertNull(recipes.select("crucible_furnace", "minecraft:raw_copper", 3));
        assertEquals(4, recipes.select("loom", "minecraft:string", 4).work);
        assertEquals(32, recipes.select("hand_spindle", "firstworks:retted_fibre", 2).work);
    }

    @Test public void catalystIsRequiredOnTheRightStation() throws Exception {
        String name = "gametest_required_catalyst.json";
        Files.copy(java.nio.file.Paths.get("../src/test/resources/data/firstworks/recipe", name),
                config.getRoot().toPath().resolve(name));
        LegacyProcesses recipes = new LegacyProcesses(config.getRoot());
        assertTrue(recipes.catalyst("pottery_wheel", "minecraft:stick"));
        assertFalse(recipes.catalyst("stone_anvil", "minecraft:stick"));
        assertNull(recipes.select("pottery_wheel", "minecraft:emerald", 1, "", 0));
        assertNull(recipes.select("pottery_wheel", "minecraft:emerald", 1, "minecraft:bone", 1));
        assertEquals("minecraft:diamond", recipes.select("pottery_wheel", "minecraft:emerald", 1,
                "minecraft:stick", 1).result);
    }

    @Test public void priorityMatchesQuernAndWorkshopReferenceFixtures() throws Exception {
        java.nio.file.Path root = java.nio.file.Paths.get("../src/test/resources/data/firstworks/recipe");
        for (String name : new String[]{"quern_priority_low", "quern_priority_tie_a", "quern_priority_tie_z",
                "workshop_priority_low", "workshop_priority_high"}) {
            String file = "gametest_" + name + ".json";
            Files.copy(root.resolve(file), config.getRoot().toPath().resolve(file));
        }
        LegacyProcesses recipes = new LegacyProcesses(config.getRoot());
        assertEquals("minecraft:emerald", recipes.select("quern", "minecraft:quartz", 1).result);
        assertEquals("minecraft:diamond", recipes.select("pottery_wheel", "minecraft:gold_nugget", 1).result);
    }

    @Test public void serverOverridesCanReplaceAndDisableDefaults() throws Exception {
        Files.write(config.newFile("ret_plant_fibre.json").toPath(), "{'disabled':true}".getBytes(StandardCharsets.UTF_8));
        String recipe = "{'type':'firstworks:brick_molding','ingredient':{'item':'minecraft:clay_ball'},"
                + "'presses':13,'result':{'id':'minecraft:brick'}}";
        Files.write(config.newFile("mold_unfired_clay_brick.json").toPath(), recipe.getBytes(StandardCharsets.UTF_8));
        LegacyProcesses recipes = new LegacyProcesses(config.getRoot());
        assertNull(recipes.barrel("firstworks:plant_fibre"));
        assertEquals(13, recipes.select("brick_mold", "minecraft:clay_ball", 1).work);
        assertEquals("minecraft:brick", recipes.select("brick_mold", "minecraft:clay_ball", 1).result);
    }
}
