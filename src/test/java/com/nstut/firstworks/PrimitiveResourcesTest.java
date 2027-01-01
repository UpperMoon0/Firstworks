package com.nstut.firstworks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PrimitiveResourcesTest {
    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/" + path + ".json"))).getAsJsonObject();
    }

    @Test
    void wornCopperHasContinuousPanelsAndAnOpenVisor() throws IOException {
        Path dir = Path.of("src/main/resources/assets/firstworks/textures/models/armor");
        var outer = javax.imageio.ImageIO.read(dir.resolve("copper_layer_1.png").toFile());
        var inner = javax.imageio.ImageIO.read(dir.resolve("copper_layer_2.png").toFile());
        var boots = javax.imageio.ImageIO.read(dir.resolve("copper_boots.png").toFile());
        for (var layer : List.of(outer, inner, boots)) {
            assertEquals(64, layer.getWidth());
            assertEquals(32, layer.getHeight());
        }
        // The visor wraps around the helmet, with a small fastener on each side.
        for (int y = 8; y < 16; y++) {
            for (int x = 0; x < 32; x++) {
                boolean slit = y == 11 || y == 12;
                boolean fastener = x >= 2 && x <= 4 || x >= 19 && x <= 21;
                assertEquals(slit && !fastener ? 0 : 255, outer.getRGB(x, y) >>> 24);
            }
        }
        // Distinct right and left highlights in the continuous eight-pixel front and back.
        assertEquals(0xff8a4129, inner.getRGB(4, 4));
        assertEquals(0xff9c4e31, inner.getRGB(8, 4));
        assertEquals(0xff54281a, inner.getRGB(16, 4));
        assertEquals(0xffc15a36, inner.getRGB(20, 4));
        for (int y = 20; y < 32; y++) {
            for (int x = 16; x < 40; x++)
                assertEquals(255, outer.getRGB(x, y) >>> 24, "Chest at " + x + "," + y);
            for (int x = 0; x < 16; x++)
                assertEquals(y >= 29 ? 255 : 0, boots.getRGB(x, y) >>> 24, "Boot at " + x + "," + y);
            assertEquals(y < 24 ? 255 : 0, outer.getRGB(47, y) >>> 24, "Inner shoulder at " + y);
            assertEquals(y < 22 ? 255 : 0, outer.getRGB(44, y) >>> 24, "Outer shoulder at " + y);
            for (int x = 0; x < 16; x++) {
                assertEquals(y >= 29 ? 255 : 0, boots.getRGB(40 + x, y - 16) >>> 24, "Lining at " + y);
                assertEquals(0, outer.getRGB(40 + x, y - 16) >>> 24, "Helmet overlay at " + y);
                assertEquals(0, outer.getRGB(x, y) >>> 24, "Unused leg at " + y);
                boolean knee = (y == 25 || y == 27) && (x == 5 || x == 6);
                boolean band = y == 26;
                assertEquals(knee || band ? 255 : 0, inner.getRGB(x, y) >>> 24,
                        "Inner leg at " + x + "," + y);
            }
        }
    }

    @Test
    void fluidNamesAndBuckets() throws IOException {
        var english = json("assets/firstworks/lang/en_us");
        for (String key : List.of("fluid.firstworks.tannin_solution", "block.firstworks.tannin_solution",
                "item.firstworks.tannin_solution_bucket", "item.firstworks.tannin_clay_bucket")) {
            assertTrue(english.has(key) && english.get(key).getAsString().startsWith("Tannin"), key);
        }
    }

    @Test
    void carbonateSourcesAndThroughput() throws IOException {
        String tags = "data/firstworks/tags/item/lime_sources/";
        assertEquals(JsonParser.parseString("[\"minecraft:calcite\"]"), json(tags + "mineral").get("values"));
        assertEquals(JsonParser.parseString("[\"minecraft:nautilus_shell\"]"), json(tags + "large_shell").get("values"));
        assertTrue(json(tags + "small_shell").getAsJsonArray("values").isEmpty());
        var eggs = json(tags + "eggs").getAsJsonArray("values");
        assertEquals("minecraft:egg", eggs.get(0).getAsString());
        for (int i = 1; i < eggs.size(); i++) assertFalse(eggs.get(i).getAsJsonObject().get("required").getAsBoolean());

        for (String method : List.of("smelt", "campfire")) {
            for (String source : List.of("mineral", "small_shell", "large_shell", "eggshells")) {
                boolean mineral = source.equals("mineral");
                String suffix = mineral ? "" : "_from_" + source;
                var recipe = json("data/firstworks/recipe/" + method + "_lime" + suffix);
                var result = recipe.getAsJsonObject("result");
                assertEquals("firstworks:lime", result.get("id").getAsString());
                assertEquals(mineral || source.equals("large_shell") ? 2 : 1, result.get("count").getAsInt());
                assertEquals((mineral ? 180 : 360) * (method.equals("smelt") ? 1 : 3), recipe.get("cookingtime").getAsInt());
                if (!source.equals("eggshells")) {
                    assertEquals("firstworks:lime_sources/" + source, recipe.getAsJsonObject("ingredient").get("tag").getAsString());
                }
            }
        }
    }
}
