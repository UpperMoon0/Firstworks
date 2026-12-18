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
