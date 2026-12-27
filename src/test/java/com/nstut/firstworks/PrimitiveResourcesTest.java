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
        for (var layer : List.of(outer, inner)) {
            assertEquals(64, layer.getWidth());
            assertEquals(32, layer.getHeight());
        }
        // Helmet sides and crown, chest and sleeves, boot soles, trouser legs and waist.
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                boolean visor = y >= 11 && y < 16 && x >= 9 && x < 15;
                boolean helmet = y < 8 ? x >= 8 && x < 24 : y < 16 && x < 32;
                boolean torso = y >= 20 && x >= 16 && x < 56;
                boolean caps = y >= 16 && y < 20 && (x >= 8 && x < 12 || x >= 20 && x < 36 || x >= 44 && x < 52);
                boolean boots = y >= 27 && x < 16;
                if (helmet || torso || caps || boots)
                    assertEquals(visor ? 0 : 255, outer.getRGB(x, y) >>> 24, "Outer layer at " + x + "," + y);
                if (y >= 20 && x < 16 || y >= 29 && x < 40)
                    assertEquals(255, inner.getRGB(x, y) >>> 24, "Leggings at " + x + "," + y);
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
