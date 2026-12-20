package com.nstut.firstworks;

import com.google.gson.JsonObject;
import java.util.Properties;
import org.junit.Test;
import static org.junit.Assert.*;

public class CopperSupplyTest {
    private final Properties config = new Properties();

    @Test public void worldgenCanBeDisabledWithoutRemovingSavedCopper() {
        assertTrue(new CopperSupply(config).generateOre);
        config.setProperty("generateCopperOre", "false");
        CopperSupply supply = new CopperSupply(config);
        assertFalse(supply.generateOre);
        for (String name : new String[]{"copper_ore", "raw_copper", "copper_ingot", "copper_knife"})
            assertTrue(supply.registers(name));
    }

    @Test public void ingotAndRawProvidersAreIndependent() {
        config.setProperty("copperIngotItem", "example:ingot_copper");
        CopperSupply supply = new CopperSupply(config);
        assertTrue(supply.generateOre);
        assertFalse(supply.registers("copper_ingot"));
        assertTrue(supply.registers("raw_copper"));
        config.remove("copperIngotItem");
        config.setProperty("rawCopperItem", "example:copper_chunk");
        supply = new CopperSupply(config);
        assertFalse(supply.generateOre);
        assertFalse(supply.registers("copper_ore"));
        assertFalse(supply.registers("raw_copper"));
        assertTrue(supply.registers("copper_ingot"));
    }

    @Test public void recipesKeepComponentsAndRespectPackOverrides() {
        config.setProperty("rawCopperItem", "example:chunk");
        config.setProperty("copperIngotItem", "example:ingot");
        CopperSupply supply = new CopperSupply(config);
        JsonObject recipe = new JsonObject(), input = new JsonObject(), output = new JsonObject();
        recipe.add("ingredient", input);
        recipe.add("result", output);
        input.addProperty("item", CopperSupply.RAW);
        output.addProperty("id", CopperSupply.INGOT);
        output.addProperty("count", 3);
        supply.resolve(recipe);
        assertEquals("example:chunk", input.get("item").getAsString());
        assertEquals("example:ingot", output.get("id").getAsString());
        assertEquals(3, output.get("count").getAsInt());
        input.addProperty("item", CopperSupply.INGOT);
        output.addProperty("id", "pack:custom");
        supply.resolve(recipe);
        assertEquals("example:ingot", input.get("item").getAsString());
        assertEquals("pack:custom", output.get("id").getAsString());
    }

    @Test public void rejectInvalidOrUnavailableProviders() {
        for (String bad : new String[]{"invalid", "minecraft:air", "firstworks:raw_copper", "bad:two:extra"}) {
            config.setProperty("copperIngotItem", bad);
            assertThrows(IllegalArgumentException.class, () -> new CopperSupply(config));
        }
        config.setProperty("copperIngotItem", "example:missing");
        assertThrows(IllegalStateException.class, () -> new CopperSupply(config).validate(CopperSupply.RAW::equals));
        config.setProperty("rawCopperItem", "example:missing");
        assertThrows(IllegalArgumentException.class, () -> new CopperSupply(config));
    }
}
