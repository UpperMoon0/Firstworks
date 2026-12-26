package com.nstut.firstworks;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class QuernManualOnlyTest {
    private static final Path QUERN_PACKAGE = Path.of("src/main/java/com/nstut/firstworks/content/quern");

    @Test
    public void everyMortarIngredientHasAStationaryRecipe() throws Exception {
        var folder = Path.of("src/main/resources/data/firstworks/recipe");
        try (var files = Files.list(folder)) {
            var recipes = new java.util.ArrayList<com.google.gson.JsonObject>();
            for (var file : files.filter(f -> f.toString().endsWith(".json")).toList())
                recipes.add(com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            for (var mortar : recipes) {
                if (!"firstworks:mortar_grinding".equals(mortar.get("type").getAsString())) continue;
                assertTrue(recipes.stream().anyMatch(q -> "firstworks:quern_grinding".equals(q.get("type").getAsString())
                        && q.get("ingredient").equals(mortar.get("ingredient"))
                        && q.getAsJsonObject("result").get("id").equals(mortar.getAsJsonObject("result").get("id"))),
                        mortar.toString());
            }
        }
    }

    @Test
    public void quernHasNoExternalPowerApi() throws Exception {
        assertFalse(Files.exists(QUERN_PACKAGE.resolve("QuernDriveable.java")));

        String entity = Files.readString(QUERN_PACKAGE.resolve("QuernBlockEntity.java"));
        assertFalse(entity.contains("QuernDriveable"));
        assertFalse(entity.contains("driveRate"));
        assertFalse(entity.contains("setDriven"));
        assertFalse(entity.contains("setDriveRate"));
        assertFalse(entity.contains("getDriveRate"));
    }

    @Test
    public void quernOnlyTicksForClientAnimation() throws Exception {
        String block = Files.readString(QUERN_PACKAGE.resolve("QuernBlock.java"));
        assertTrue(block.contains("if (!level.isClientSide) return null;"));
        assertTrue(block.contains("QuernBlockEntity::clientTick"));
        assertFalse(block.contains("QuernBlockEntity::tick"));
    }

    @Test
    public void onlyManualWorkRateIsConfigurable() throws Exception {
        String config = Files.readString(Path.of("src/main/java/com/nstut/firstworks/FirstworksConfig.java"));
        assertTrue(config.contains("quernManualWorkPerCrank"));
        assertFalse(config.contains("quernDefaultDrivenWorkPerTick"));
    }

    @Test
    public void crankAnimationUsesMonotonicForwardSteps() throws Exception {
        String entity = Files.readString(QUERN_PACKAGE.resolve("QuernBlockEntity.java"));
        assertTrue(entity.contains("rotationSteps += workAmount"));
        assertTrue(entity.contains("putLong(\"RotationSteps\", rotationSteps)"));
        assertTrue(entity.contains("rotationTarget = rotationSteps * 45.0D"));
        assertTrue(entity.contains("diff * 0.65D"),
                "Animation catch-up must accelerate for large forward backlogs");
        assertFalse(entity.contains("while (diff"),
                "Animation must not select a shortest path that can reverse");
        assertFalse(entity.contains("rotation = (rotation + 45F) % 360F"));
    }
}
