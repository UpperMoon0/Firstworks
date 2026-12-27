package com.nstut.firstworks;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import javax.imageio.ImageIO;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Guards the 0.0.14 workshop art pass against accidental placeholder regressions. */
public class WorkshopVisualAssetTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/firstworks");
    private static final Path JAVA = Path.of("src/main/java/com/nstut/firstworks");

    @Test
    public void workstationModelsAreNotPlaceholderCubes() throws Exception {
        for (String name : List.of(
                "bellows", "pottery_wheel", "stone_anvil",
                "crucible_furnace")) {
            Path model = ASSETS.resolve("models/block/" + name + ".json");
            assertTrue(Files.exists(model), "Missing workstation model: " + name);
            String json = Files.readString(model);
            assertFalse(json.contains("minecraft:block/cube_all"), "Placeholder cube model: " + name);
            assertTrue(json.contains("\"elements\""), "Workstation must define real geometry: " + name);
        }
    }

    @Test
    public void animatedWorkstationsHaveDedicatedMovingParts() {
        for (String path : List.of(
                "models/block/bellows_bag.json",
                "models/block/bellows_top.json",
                "models/block/pottery_wheel_head.json",
                "models/block/crucible_furnace_contents.json")) {
            assertTrue(Files.exists(ASSETS.resolve(path)), "Missing animated model part: " + path);
        }
    }

    @Test
    public void workshopInventoryModelsAreThreeDimensional() throws Exception {
        for (String name : List.of(
                "bellows", "pottery_wheel", "stone_anvil", "crucible_furnace",
                "unfired_casting_mold", "casting_mold",
                "unfired_crucible", "crucible", "unfired_tuyere", "tuyere")) {
            Path model = ASSETS.resolve("models/item/" + name + ".json");
            assertTrue(Files.exists(model), "Missing item model: " + name);
            String json = Files.readString(model);
            assertFalse(json.contains("minecraft:item/generated"), "Flat generated item model: " + name);
        }
    }

    @Test
    public void inventoryPixelArtHasCrispEdges() throws Exception {
        for (String name : List.of("block/resin_scar_overlay", "item/annealed_copper_billet",
                "item/cast_copper_billet", "item/copper_knife", "item/field_guide", "item/grog",
                "item/hafting_compound", "item/heavy_leather", "item/lime", "item/plaster",
                "item/refractory_brick", "item/refractory_clay", "item/resin", "item/resin_tap",
                "item/stone_hammer", "item/unfired_refractory_brick")) {
            var sprite = ImageIO.read(ASSETS.resolve("textures/" + name + ".png").toFile());
            assertTrue(sprite != null && sprite.getWidth() == 16 && sprite.getHeight() == 16, name);
            int solid = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int alpha = sprite.getRGB(x, y) >>> 24;
                    assertTrue(alpha == 0 || alpha == 255, name + " has a soft edge at " + x + "," + y);
                    if (alpha == 255) solid++;
                }
            }
            assertTrue(solid > 0 && solid < 256, name + " needs a visible shape on transparency");
        }
    }

    @Test
    public void refractoryBrickItemsUseTransparent16PixelSprites() throws Exception {
        for (String name : List.of("unfired_refractory_brick", "refractory_brick")) {
            String model = Files.readString(ASSETS.resolve("models/item/" + name + ".json"));
            assertTrue(model.contains("minecraft:item/generated"), "Brick item should use a sprite: " + name);
            assertTrue(model.contains("firstworks:item/" + name), "Brick item should reference its sprite: " + name);
            var sprite = ImageIO.read(ASSETS.resolve("textures/item/" + name + ".png").toFile());
            assertTrue(sprite != null && sprite.getWidth() == 16 && sprite.getHeight() == 16,
                    "Brick sprite must be 16x16: " + name);
            assertTrue(sprite.getColorModel().hasAlpha() && (sprite.getRGB(0, 0) >>> 24) == 0,
                    "Brick sprite needs a transparent background: " + name);
        }
    }

    @Test
    public void shapedWorkstationsUseGeometryMatchedCollision() throws Exception {
        for (String path : List.of(
                "content/BellowsBlock.java",
                "content/workshop/PotteryWheelBlock.java",
                "content/workshop/StoneAnvilBlock.java",
                "content/workshop/CrucibleFurnaceBlock.java")) {
            String src = Files.readString(JAVA.resolve(path));
            assertTrue(src.contains("getCollisionShape"), "Missing custom collision shape: " + path);
            assertTrue(src.contains("VoxelShape"), "Workstation collision must use explicit geometry: " + path);
        }
    }

    @Test
    public void scarFacesOnlyCoverTheCutOnBothModels() throws Exception {
        var pixels = ImageIO.read(ASSETS.resolve("textures/block/resin_scar_overlay.png").toFile());
        for (String name : List.of("resin_scar", "resin_scar_1", "resin_scar_2", "resin_scar_3", "resin_tap_cut")) {
            var model = com.google.gson.JsonParser.parseString(
                    Files.readString(ASSETS.resolve("models/block/" + name + ".json"))).getAsJsonObject();
            int visible = 0;
            for (var part : model.getAsJsonArray("elements")) {
                var faces = part.getAsJsonObject().getAsJsonObject("faces");
                var front = faces.getAsJsonObject("south");
                if (!front.get("texture").getAsString().equals("#scar")) continue;
                assertTrue(faces.size() == 1, name + " has a backing around the cut");
                var uv = front.getAsJsonArray("uv");
                for (int y = uv.get(1).getAsInt(); y < uv.get(3).getAsInt(); y++) {
                    for (int x = uv.get(0).getAsInt(); x < uv.get(2).getAsInt(); x++) {
                        assertTrue((pixels.getRGB(x, y) >>> 24) == 255, name + " samples outside the cut");
                        visible++;
                    }
                }
            }
            assertTrue(visible > 0 && visible < 64, name + " should leave bark visible");
        }
    }

    @Test
    public void resinScarShowsFacingAndGrowthStateInWorld() throws Exception {
        String blockstate = Files.readString(ASSETS.resolve("blockstates/resin_scar.json"));
        for (int age = 0; age <= 3; age++) {
            for (String facing : List.of("north", "east", "south", "west")) {
                assertTrue(blockstate.contains("age=" + age + ",facing=" + facing),
                        "Missing resin scar state age=" + age + " facing=" + facing);
            }
        }
        for (String model : List.of("resin_scar.json", "resin_scar_1.json", "resin_scar_2.json", "resin_scar_3.json")) {
            assertTrue(Files.exists(ASSETS.resolve("models/block/" + model)),
                    "Missing resin scar growth model: " + model);
        }
    }
}
