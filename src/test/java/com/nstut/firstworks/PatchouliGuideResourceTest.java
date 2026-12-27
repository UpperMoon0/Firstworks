package com.nstut.firstworks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PatchouliGuideResourceTest {
    private static final Path ROOT = Path.of("src/main/resources");
    private static final String BOOK = "data/firstworks/patchouli_books/field_guide/book.json";
    private static final String ASSET_ROOT = "assets/firstworks/patchouli_books/field_guide/en_us/";

    @Test
    void fieldGuideResourcesArePresentAndValidJson() throws Exception {
        List<String> paths = List.of(
                BOOK,
                ASSET_ROOT + "categories/getting_started.json",
                ASSET_ROOT + "categories/workstations.json",
                ASSET_ROOT + "entries/getting_started/first_steps.json",
                ASSET_ROOT + "entries/workstations/stone_anvil.json",
                ASSET_ROOT + "entries/workstations/loom.json",
                ASSET_ROOT + "entries/workstations/mortar.json",
                ASSET_ROOT + "entries/workstations/crucible.json",
                ASSET_ROOT + "entries/workstations/barrel.json",
                ASSET_ROOT + "entries/workstations/hand_spindle.json",
                "data/firstworks/recipe/field_guide.json"
        );

        for (String path : paths) {
            Path file = ROOT.resolve(path);
            assertTrue(Files.isRegularFile(file), "Missing guide resource: " + path);
            assertDoesNotThrow(() -> JsonParser.parseString(Files.readString(file)), "Invalid JSON: " + path);
        }
    }

    @Test
    void guideRecipesShareIngredientsAndSelectOneReader() throws Exception {
        JsonObject recipe = JsonParser.parseString(
                Files.readString(ROOT.resolve("data/firstworks/recipe/field_guide.json"))).getAsJsonObject();
        var plain = JsonParser.parseString(Files.readString(
                ROOT.resolve("data/firstworks/recipe/field_guide_plain.json"))).getAsJsonObject();
        assertEquals(recipe.get("ingredients"), plain.get("ingredients"));
        var reader = recipe.getAsJsonArray("neoforge:conditions").get(0).getAsJsonObject();
        assertEquals("neoforge:mod_loaded", reader.get("type").getAsString());
        assertEquals("patchouli", reader.get("modid").getAsString());
        var inverse = plain.getAsJsonArray("neoforge:conditions").get(0).getAsJsonObject();
        assertEquals("neoforge:not", inverse.get("type").getAsString());
        assertEquals(reader, inverse.get("value"));
        assertEquals("minecraft:written_book", plain.getAsJsonObject("result").get("id").getAsString());

        JsonObject result = recipe.getAsJsonObject("result");
        assertEquals("patchouli:guide_book", result.get("id").getAsString());
        assertEquals("firstworks:field_guide",
                result.getAsJsonObject("components").get("patchouli:book").getAsString());
    }

    @Test
    void bookUsesResourcePackContentAndHasBothCoreCategories() throws Exception {
        JsonObject book = JsonParser.parseString(Files.readString(ROOT.resolve(BOOK))).getAsJsonObject();
        assertTrue(book.get("use_resource_pack").getAsBoolean());

        JsonObject firstSteps = JsonParser.parseString(Files.readString(
                ROOT.resolve(ASSET_ROOT + "entries/getting_started/first_steps.json"))).getAsJsonObject();
        assertEquals("firstworks:getting_started", firstSteps.get("category").getAsString());

        JsonObject anvil = JsonParser.parseString(Files.readString(
                ROOT.resolve(ASSET_ROOT + "entries/workstations/stone_anvil.json"))).getAsJsonObject();
        assertEquals("firstworks:workstations", anvil.get("category").getAsString());
    }
    @Test
    void allGuideEntriesHaveValidCategoriesAndRecipeReferences() throws Exception {
        Path content = ROOT.resolve(ASSET_ROOT);
        try (var files = Files.walk(content.resolve("entries"))) {
            var entries = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(36, entries.size());
            for (Path file : entries) {
                var entry = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                String category = entry.get("category").getAsString().substring("firstworks:".length());
                assertTrue(Files.exists(content.resolve("categories/" + category + ".json")), file.toString());
                assertFalse(entry.getAsJsonArray("pages").isEmpty(), file.toString());
                for (var element : entry.getAsJsonArray("pages")) {
                    var page = element.getAsJsonObject();
                    String type = page.get("type").getAsString();
                    assertTrue(List.of("patchouli:text", "patchouli:crafting", "patchouli:smelting", "patchouli:image").contains(type));
                    if (type.equals("patchouli:image")) {
                        assertFalse(page.getAsJsonArray("images").isEmpty());
                        for (var image : page.getAsJsonArray("images")) {
                            String id = image.getAsString();
                            assertTrue(id.startsWith("firstworks:textures/guide/"), id);
                            var png = javax.imageio.ImageIO.read(ROOT.resolve("assets/firstworks")
                                    .resolve(id.substring("firstworks:".length())).toFile());
                            assertEquals(256, png.getWidth(), id);
                            assertEquals(256, png.getHeight(), id);
                        }
                    }
                    if (page.has("recipe")) {
                        String id = page.get("recipe").getAsString().substring("firstworks:".length());
                        assertTrue(Files.exists(ROOT.resolve("data/firstworks/recipe/" + id + ".json")), id);
                    } else assertFalse(page.get("text").getAsString().isBlank());
                }
            }
        }
        try (var files = Files.list(content.resolve("categories"))) { assertEquals(8, files.count()); }
    }

    @Test
    void bookTextureAndRequiredDependencyArePackagedCorrectly() throws Exception {
        JsonObject book = JsonParser.parseString(Files.readString(ROOT.resolve(BOOK))).getAsJsonObject();
        assertEquals("firstworks:field_guide", book.get("model").getAsString());
        JsonObject model = JsonParser.parseString(Files.readString(
                ROOT.resolve("assets/firstworks/models/item/field_guide.json"))).getAsJsonObject();
        assertEquals("firstworks:item/field_guide", model.getAsJsonObject("textures").get("layer0").getAsString());
        var image = javax.imageio.ImageIO.read(ROOT.resolve("assets/firstworks/textures/item/field_guide.png").toFile());
        assertEquals(16, image.getWidth()); assertEquals(16, image.getHeight());
        assertTrue(image.getColorModel().hasAlpha());
        assertEquals(0, image.getRGB(0, 0) >>> 24);
        assertTrue(Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml")).replace("\r", "")
                .contains("modId=\"patchouli\"\ntype=\"optional\""));
    }

    @Test
    void everyBundledRecipeIsCoveredByTheReference() throws Exception {
        var crafting = JsonParser.parseString(Files.readString(ROOT.resolve(ASSET_ROOT +
                "entries/integration/crafting_reference.json"))).getAsJsonObject().getAsJsonArray("pages");
        var processing = JsonParser.parseString(Files.readString(ROOT.resolve(ASSET_ROOT +
                "entries/integration/processing_reference.json"))).getAsJsonObject().getAsJsonArray("pages");
        var recipeIds = new java.util.HashSet<String>();
        crafting.forEach(p -> recipeIds.add(p.getAsJsonObject().get("recipe").getAsString()));
        var titles = new java.util.HashSet<String>();
        processing.forEach(p -> titles.add(p.getAsJsonObject().get("title").getAsString().toLowerCase(java.util.Locale.ROOT)));
        try (var files = Files.list(ROOT.resolve("data/firstworks/recipe"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                var recipe = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                String type = recipe.get("type").getAsString();
                String id = file.getFileName().toString().replace(".json", "");
                if (id.equals("field_guide_plain")) continue; // Mutually exclusive with the illustrated guide.
                // A conditional recipe may be absent. A live smelting page would then fail to render.
                if (type.startsWith("minecraft:crafting_")
                        || (type.equals("minecraft:smelting") && !recipe.has("neoforge:conditions")))
                    assertTrue(recipeIds.contains("firstworks:" + id), id);
                else {
                    String title = switch (id) {
                        case "campfire_tuyere" -> "firing an air pipe";
                        case "wheel_tuyere" -> "shaping an air pipe";
                        case "bread_from_campfire_dough" -> "campfire bread";
                        case "bread_from_smoking_dough" -> "smoker bread";
                        case "mold_unfired_clay_brick" -> "mold clay brick";
                        case "mold_unfired_refractory_brick" -> "mold firebrick";
                        case "weave_cloth_from_string" -> "weave string";
                        case "campfire_anneal_copper" -> "campfire annealing";
                        case "campfire_casting_mold" -> "campfire mold";
                        case "campfire_leather_from_tannin_soaked_hide" -> "campfire leather";
                        case "campfire_lime_from_eggshells" -> "campfire eggshells";
                        case "campfire_lime_from_large_shell" -> "campfire shell";
                        case "campfire_lime_from_small_shell" -> "small shells";
                        case "campfire_refractory_brick" -> "campfire firebrick";
                        case "smelt_lime_from_small_shell" -> "small shell lime";
                        case "grind_grog_from_clay_bucket" -> "grind clay bucket";
                        case "grind_grog_from_clay_cup" -> "grind clay cup";
                        case "grind_grog_from_flower_pot" -> "grind flower pot";
                        case "quern_grog_from_clay_bucket" -> "quern clay bucket";
                        case "quern_grog_from_clay_cup" -> "quern clay cup";
                        case "quern_grog_from_flower_pot" -> "quern flower pot";
                        default -> id.replace('_', ' ');
                    };
                    assertTrue(title.length() <= 20, "Long reference heading: " + title);
                    assertTrue(titles.contains(title), id);
                }
            }
        }
    }

}
