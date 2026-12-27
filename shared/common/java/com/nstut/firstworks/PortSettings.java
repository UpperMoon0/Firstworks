package com.nstut.firstworks;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Server gameplay defaults and bounds from the reference FirstworksConfig. */
final class PortSettings {
    static volatile PortSettings active = new PortSettings(new Properties());

    final HeatReadout.Unit heatTemperatureUnit;
    final boolean enableBarkDrops;
    final boolean enablePlantFibreDrops;
    final boolean enableResinScarring;
    final boolean enableAirAutomation;
    final boolean workHud;
    final boolean loomInputAssistance;
    final boolean replaceAnimalLeatherDrops;
    final boolean addAnimalBoneDrops;
    final boolean bindVanillaToolRecipes;
    final boolean bindPrimitiveVanillaTools;
    final boolean bindMetalVanillaTools;
    final boolean enableTextileProgression;
    final boolean enableMasonryProgression;
    final boolean enableGrainProgression;
    final boolean enablePrimitiveCopperProgression;
    final boolean rainFillsBarrels;
    final int rainFillAmount;
    final int charcoalCarbonizeDuration;
    final int charcoalMinLogs;
    final int charcoalMaxLogs;
    final int charcoalSealWindow;
    final double charcoalNormalYield;
    final double charcoalBreachedYield;
    final double plantFibreHandChance;
    final int mortarTapMin;
    final int mortarTapMax;
    final int burnIntervalTicks;
    final double burnDamageMultiplier;
    final int mortarTapPreference;
    final int mortarTapTicks;
    final int quernManualWorkPerCrank;
    final boolean enableMetalCastingProgression;
    final int crucibleBaseTemperature;
    final int crucibleBoostTemperature;
    final double crucibleHeatingRate;
    final double stationCoolingRate;
    final int kilnHeatingTicks;
    final int bellowsCapacity;
    final int airPipeCapacity;
    final int smelterAirCapacity;
    final int bellowsProduction;
    final int airUseLow;
    final int airUseMedium;
    final int airUseHigh;
    final int bellowsCooldownTicks;
    final int bellowsFoodCost;
    private static final String MAXIMA = "firstworks:cast_iron_billet=1250,minecraft:copper_ingot=1100,firstworks:cast_copper_billet=1100,"
            + "firstworks:copper_plate=1100,firstworks:annealed_copper_billet=1100,minecraft:iron_ingot=1250,minecraft:gold_ingot=1000";
    private final java.util.Map<String, Integer> itemMaxima = new java.util.HashMap<>();
    private final int defaultMaximum;
    final boolean enableAmbientCooling;
    final boolean requireTongsForPickup;
    final boolean requireHeatProtection;
    final int hotHandlingThresholdCelsius;

    static void load(Path configDirectory) {
        Path file = configDirectory.resolve("firstworks.properties");
        if (!Files.exists(file)) return;
        Properties values = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            values.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            if (!HeatData.NATIVE_COPPER) throw new IllegalStateException("Cannot read copper registry settings from " + file, e);
            java.util.logging.Logger.getLogger("firstworks").warning("Ignoring " + file + " due to " + e);
            return;
        }
        if (!HeatData.NATIVE_COPPER) CopperSupply.active = new CopperSupply(values);
        try {
            active = new PortSettings(values);
        } catch (IllegalArgumentException e) {
            java.util.logging.Logger.getLogger("firstworks").warning("Ignoring " + file + " due to " + e);
        }
    }

    PortSettings(Properties p) {
        heatTemperatureUnit = HeatReadout.Unit.valueOf(p.getProperty("heatTemperatureUnit", "CELSIUS").trim());
        workHud = flag(p, "workHud", true);
        loomInputAssistance = flag(p, "loomInputAssistance", false);
        replaceAnimalLeatherDrops = flag(p, "replaceAnimalLeatherDrops", true);
        addAnimalBoneDrops = flag(p, "addAnimalBoneDrops", true);
        bindVanillaToolRecipes = flag(p, "bindVanillaToolRecipes", true);
        bindPrimitiveVanillaTools = flag(p, "bindPrimitiveVanillaTools", true);
        bindMetalVanillaTools = flag(p, "bindMetalVanillaTools", true);
        enableTextileProgression = flag(p, "enableTextileProgression", true);
        enableMasonryProgression = flag(p, "enableMasonryProgression", true);
        enableGrainProgression = flag(p, "enableGrainProgression", true);
        enablePrimitiveCopperProgression = flag(p, "enablePrimitiveCopperProgression", true);
        rainFillsBarrels = flag(p, "rainFillsBarrels", true);
        rainFillAmount = integer(p, "rainFillAmount", 100, 1, 4000);
        charcoalCarbonizeDuration = integer(p, "charcoalCarbonizeDuration", 6000, 20, 72000);
        charcoalMinLogs = integer(p, "charcoalMinLogs", 4, 4, 64);
        charcoalMaxLogs = integer(p, "charcoalMaxLogs", 64, 4, 256);
        charcoalSealWindow = integer(p, "charcoalSealWindow", 1200, 20, 6000);
        charcoalNormalYield = decimal(p, "charcoalNormalYield", 0.75D, 0.05D, 1.0D);
        charcoalBreachedYield = decimal(p, "charcoalBreachedYield", 0.25D, 0.0D, 1.0D);
        plantFibreHandChance = decimal(p, "plantFibreHandChance", 0.30D, 0.0D, 1.0D);
        mortarTapMin = integer(p, "mortarTapMin", 1, 1, 20);
        mortarTapMax = integer(p, "mortarTapMax", 20, 1, 20);
        burnIntervalTicks = integer(p, "burnIntervalTicks", 20, 10, 1200);
        burnDamageMultiplier = decimal(p, "burnDamageMultiplier", 1.0, 0.0, 10.0);
        mortarTapPreference = integer(p, "mortarTapPreference", 0, 0, 20);
        mortarTapTicks = integer(p, "mortarTapTicks", 6, 1, 20);
        quernManualWorkPerCrank = integer(p, "quernManualWorkPerCrank", 5, 1, 100);
        enableMetalCastingProgression = flag(p, "enableMetalCastingProgression", true);
        crucibleBaseTemperature = integer(p, "crucibleBaseTemperature", 800, 21, 5000);
        crucibleBoostTemperature = Math.max(crucibleBaseTemperature, integer(p, "crucibleBoostTemperature", 1150, 21, 5000));
        crucibleHeatingRate = decimal(p, "crucibleHeatingRate", 1, 0.01, 100);
        stationCoolingRate = decimal(p, "stationCoolingRate", 0.25, 0.01, 100);
        kilnHeatingTicks = integer(p, "kilnHeatingTicks", 600, 20, 72000);
        enableBarkDrops = flag(p, "enableBarkDrops", true);
        enablePlantFibreDrops = flag(p, "enablePlantFibreDrops", true);
        enableResinScarring = flag(p, "enableResinScarring", true);
        enableAirAutomation = flag(p, "enableAirAutomation", true);
        bellowsCapacity = integer(p, "bellowsCapacity", 500, 1, 10000);
        airPipeCapacity = integer(p, "airPipeCapacity", 100, 1, 10000);
        smelterAirCapacity = integer(p, "smelterAirCapacity", 250, 1, 10000);
        bellowsProduction = integer(p, "bellowsProduction", 250, 1, 10000);
        airUseLow = integer(p, "airUseLow", 4, 1, 10000);
        airUseMedium = integer(p, "airUseMedium", 6, 1, 10000);
        airUseHigh = integer(p, "airUseHigh", 10, 1, 10000);
        bellowsCooldownTicks = integer(p, "bellowsCooldownTicks", 20, 1, 1200);
        bellowsFoodCost = integer(p, "bellowsFoodCost", 1, 0, 20);
        defaultMaximum = integer(p, "defaultMaxHeatCelsius", 1000, 21, 5000);
        String entries = p.getProperty("itemMaxHeatCelsius", MAXIMA).trim();
        if (!entries.isEmpty()) {
            for (String entry : entries.split(",", -1)) {
                String[] pair = entry.split("=", -1);
                if (pair.length != 2 || !pair[0].trim().matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+"))
                    throw new IllegalArgumentException(entry);
                int limit = Integer.parseInt(pair[1].trim());
                if (limit < 21 || limit > 5000) throw new IllegalArgumentException(entry);
                itemMaxima.put(pair[0].trim(), limit);
            }
        }
        enableAmbientCooling = flag(p, "enableAmbientCooling", true);
        requireTongsForPickup = flag(p, "requireTongsForPickup", true);
        requireHeatProtection = flag(p, "requireHeatProtection", true);
        hotHandlingThresholdCelsius = integer(p, "hotHandlingThresholdCelsius", 500, 21, 5000);
        if (charcoalMinLogs > charcoalMaxLogs) throw new IllegalArgumentException("charcoalMinLogs > charcoalMaxLogs");
    }

    int maximum(String item) {
        // Legacy ingots inherit the copper limit unless the pack specifies their own ID.
        if (item.equals(CopperSupply.active.ingot) && !itemMaxima.containsKey(item)) item = "minecraft:copper_ingot";
        return itemMaxima.getOrDefault(item, defaultMaximum);
    }

    // Only called for vanilla recipe IDs in the generated replacement and removal tables.
    boolean changeVanilla(String name) {
        if (name.equals("leather")) return replaceAnimalLeatherDrops;
        if (name.equals("bread") || name.equals("cookie") || name.equals("cake")) return enableGrainProgression;
        if (Foundry.vanillaCooking(name)) return enableMetalCastingProgression;
        if (name.equals("furnace") || name.startsWith("copper_ingot_from_")) return enablePrimitiveCopperProgression;
        if (Progression.MASONRY.vanilla.contains(name)) return enableMasonryProgression;
        if (name.endsWith("_bed") || name.equals("white_wool_from_string") || name.equals("string_to_wool"))
            return enableTextileProgression;
        if (name.startsWith("wooden_") || name.startsWith("stone_"))
            return bindVanillaToolRecipes && bindPrimitiveVanillaTools;
        return bindVanillaToolRecipes && bindMetalVanillaTools;
    }

    boolean disabledRecipe(String name) {
        if (Progression.MASONRY.bound.contains(name)) return !enableMasonryProgression;
        return !enableTextileProgression && (name.equals("wash_raw_fleece") || name.equals("fleece_dyeing")
                || name.equals("wool_block") || name.equals("textile_bed"));
    }

    static boolean flag(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key, Boolean.toString(fallback)).trim();
        if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false"))
            throw new IllegalArgumentException("Invalid boolean for " + key);
        return Boolean.parseBoolean(value);
    }

    private static int integer(Properties p, String key, int fallback, int min, int max) {
        int value = Integer.parseInt(p.getProperty(key, Integer.toString(fallback)).trim());
        if (value < min || value > max) throw new IllegalArgumentException("Invalid value for " + key);
        return value;
    }

    private static double decimal(Properties p, String key, double fallback, double min, double max) {
        double value = Double.parseDouble(p.getProperty(key, Double.toString(fallback)).trim());
        if (!Double.isFinite(value) || value < min || value > max)
            throw new IllegalArgumentException("Invalid value for " + key);
        return value;
    }
}
