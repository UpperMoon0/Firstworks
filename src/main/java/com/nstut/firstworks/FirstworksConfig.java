package com.nstut.firstworks;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FirstworksConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_BARK_DROPS = BUILDER
            .comment("Drop Tree Bark when stripping logs. Disabling drops preserves stripping and tool wear.").define("enableBarkDrops", true);
    public static final ModConfigSpec.BooleanValue ENABLE_PLANT_FIBRE_DROPS = BUILDER
            .comment("Drop Plant Fibre from tagged plants, including guaranteed knife harvests.").define("enablePlantFibreDrops", true);
    public static final ModConfigSpec.BooleanValue ENABLE_RESIN_SCARRING = BUILDER
            .comment("Allow knives to cut new resin scars. Existing scars and taps keep working.").define("enableResinScarring", true);
    public static final ModConfigSpec.BooleanValue ENABLE_AIR_AUTOMATION = BUILDER
            .comment("Expose fluid handlers on Bellows, Air Pipes and Smelters for external automation. Reopen the world after changes.").worldRestart().define("enableAirAutomation", true);
    public static final ModConfigSpec.BooleanValue REPLACE_ANIMAL_LEATHER = BUILDER
            .comment("Replace leather from entity types in #firstworks:leather_drops_as_raw_hide with Firstworks raw hide,",
                    "and rewrite vanilla's 4-rabbit-hide crafting recipe to yield raw hide instead of finished leather.",
                    "#firstworks:no_raw_hide_drops takes priority, allowing datapacks to exclude entries without replacing the default tag.",
                    "Disable this when a modpack manages hide acquisition entirely through loot tables.")
            .define("replaceAnimalLeatherDrops", true);

    public static final ModConfigSpec.BooleanValue ADD_ANIMAL_BONE_DROPS = BUILDER
            .comment("Add 1-2 bones to entities in #firstworks:drops_bones.",
                    "#firstworks:no_bone_drops takes priority, allowing datapacks to exclude entries without replacing the default tag.",
                    "The default list contains vertebrate animals and deliberately excludes squid, bees, allays, and undead horses.")
            .define("addAnimalBoneDrops", true);

    public static final ModConfigSpec.BooleanValue BIND_VANILLA_TOOL_RECIPES = BUILDER
            .comment("Require fibre bindings in vanilla wooden and stone tools, and strong bindings plus copper fasteners in vanilla metal and diamond tools.",
                    "Disable this to retain vanilla tool recipes while keeping the Firstworks cordage materials available.",
                    "Changing this option requires a datapack reload or game restart.")
            .define("bindVanillaToolRecipes", true);
    public static final ModConfigSpec.BooleanValue BIND_PRIMITIVE_VANILLA_TOOLS = BUILDER
            .comment("Require #firstworks:primitive_bindings for vanilla wooden and stone tools.")
            .define("bindPrimitiveVanillaTools", true);
    public static final ModConfigSpec.BooleanValue BIND_METAL_VANILLA_TOOLS = BUILDER
            .comment("Require a Copper Fastener and #firstworks:strong_bindings for vanilla iron, gold, and diamond tools. Iron shears require only the fastener alongside the ingots.")
            .define("bindMetalVanillaTools", true);

    public static final ModConfigSpec.BooleanValue ENABLE_TEXTILE_PROGRESSION = BUILDER
            .comment("Replace sheep wool drops with colored fleece, remove String-to-Wool, and require Cloth and Clean Wool for beds.",
                    "Disable this to restore vanilla sheep, wool, and bed progression while keeping Firstworks textile items available.",
                    "Changing this option requires a datapack reload or game restart.")
            .define("enableTextileProgression", true);

    public static final ModConfigSpec.BooleanValue ENABLE_MASONRY_PROGRESSION = BUILDER
            .comment("Require mortar for brick families and remove direct raw-to-brick stonecutting shortcuts.",
                    "Disable to keep vanilla brick recipes. Molding, firing and mortar remain available for copper workshops.",
                    "Changing this option requires a datapack reload or game restart.")
            .define("enableMasonryProgression", true);

    public static final ModConfigSpec.BooleanValue ENABLE_GRAIN_PROGRESSION = BUILDER
            .comment("Route wheat through the Firstworks flour/dough pipeline: override the winning Bread, Cookie, and Cake recipes",
                    "so they require #c:doughs/wheat / #c:flours/wheat instead of raw wheat.",
                    "Disable this to stop Firstworks from rewriting those recipe ids; vanilla or another datapack/mod may then supply them.",
                    "The Quern, Flour, and Dough items remain available either way.",
                    "Changing this option requires a datapack reload or game restart.")
            .define("enableGrainProgression", true);

    public static final ModConfigSpec.BooleanValue ENABLE_METAL_CASTING_PROGRESSION = BUILDER
            .comment("Route vanilla iron and gold ores through casting instead of smelting or blasting.")
            .define("enableMetalCastingProgression", true);

    public static final ModConfigSpec.BooleanValue ENABLE_PRIMITIVE_COPPER_PROGRESSION = BUILDER
            .comment("Remove vanilla copper smelting/blasting routes so copper ingots must pass through Firstworks primitive casting,",
                    "annealing, and Stone Anvil work. Require a Copper Fastener in the furnace recipe.",
                    "Disable this to retain pack furnace crafting and copper smelting/blasting recipes while keeping",
                    "all Firstworks copper workshop recipes, items, and stations available.",
                    "Changing this option requires a datapack reload or game restart.")
            .define("enablePrimitiveCopperProgression", true);

    public static final ModConfigSpec.BooleanValue RAIN_FILLS_BARRELS = BUILDER
            .comment("Allow rain to naturally fill open Barrels whose input store holds no fluid or only water.",
                    "Enabled by default; disable to keep open Barrels dry unless filled manually.",
                    "Rain does not fill Barrels whose input store already contains a non-water fluid.",
                    "Existing output fluid is never modified. Cover or enclose a Barrel to keep it dry.")
            .define("rainFillsBarrels", true);

    public static final ModConfigSpec.IntValue RAIN_FILL_AMOUNT = BUILDER
            .comment("Water (in millibuckets) gathered from rain per precipitation event.",
                    "Only used when rainFillsBarrels is enabled.")
            .defineInRange("rainFillAmount", 100, 1, 4000);

    public static final ModConfigSpec.IntValue CHARCOAL_CARBONIZE_DURATION = BUILDER
            .comment("Ticks required for an earthen charcoal mound to carbonize (default: 6000 ticks / 5 minutes).")
            .defineInRange("charcoalCarbonizeDuration", 6000, 20, 72000);

    public static final ModConfigSpec.IntValue CHARCOAL_MIN_LOGS = BUILDER
            .comment("Minimum number of connected logs required for a valid charcoal mound.")
            .defineInRange("charcoalMinLogs", 4, 4, 64);

    public static final ModConfigSpec.IntValue CHARCOAL_MAX_LOGS = BUILDER
            .comment("Maximum connected logs allowed in a single charcoal mound.")
            .defineInRange("charcoalMaxLogs", 64, 4, 256);

    public static final ModConfigSpec.IntValue CHARCOAL_SEAL_WINDOW = BUILDER
            .comment("Ticks allowed to seal the opening after ignition before the charge fails (default: 1200 ticks / 60 seconds).")
            .defineInRange("charcoalSealWindow", 1200, 20, 6000);

    public static final ModConfigSpec.DoubleValue CHARCOAL_NORMAL_YIELD = BUILDER
            .comment("Charcoal yield multiplier when the mound carbonizes without being breached.")
            .defineInRange("charcoalNormalYield", 0.75D, 0.05D, 1.0D);

    public static final ModConfigSpec.DoubleValue CHARCOAL_BREACHED_YIELD = BUILDER
            .comment("Charcoal yield multiplier if the mound is opened before carbonization completes.")
            .defineInRange("charcoalBreachedYield", 0.25D, 0.0D, 1.0D);

    public static final ModConfigSpec.DoubleValue PLANT_FIBRE_HAND_CHANCE = BUILDER
            .comment("Chance (0.0 to 1.0) to gather Plant Fibre with an empty hand or non-knife tool.",
                    "Default: 0.30",
                    "Range: 0.0 ~ 1.0")
            .defineInRange("plantFibreHandChance", 0.30D, 0.0D, 1.0D);

    public static final ModConfigSpec.IntValue MORTAR_TAP_TICKS = BUILDER
            .comment("Maximum server-held Use ticks counted as one mortar pestle strike; holding longer grinds.",
                    "The value is sampled when each use gesture begins.")
            .defineInRange("mortarTapTicks", 6, 1, 20);

    public static final ModConfigSpec.IntValue QUERN_MANUAL_WORK_PER_CRANK = BUILDER
            .comment("Work progress added per manual empty-hand crank of the Quern.",
                    "Default: 5",
                    "Range: 1 ~ 100")
            .defineInRange("quernManualWorkPerCrank", 5, 1, 100);

    public static final ModConfigSpec.IntValue DEFAULT_MAX_HEAT_CELSIUS = BUILDER
            .comment("Maximum modeled temperature for heatable items without an override. Cold is 20 Celsius; forge readiness uses the recipe minimum temperature.")
            .defineInRange("defaultMaxHeatCelsius", 1000, 21, 5000);
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ITEM_MAX_HEAT_CELSIUS = BUILDER
            .comment("Per-item maximum temperature, as namespace:item=degreesCelsius. Synced to clients. Last duplicate wins; supports modded item IDs.")
            .defineListAllowEmpty("itemMaxHeatCelsius", java.util.List.of(
                    "firstworks:cast_iron_billet=1250",
                    "firstworks:copper_plate=1100", "minecraft:copper_ingot=1100", "firstworks:cast_copper_billet=1100",
                    "firstworks:annealed_copper_billet=1100", "minecraft:iron_ingot=1250",
                    "minecraft:gold_ingot=1000"), com.nstut.firstworks.content.workshop.HeatTemperature::validOverride);
    public static final ModConfigSpec.IntValue CRUCIBLE_BASE_TEMPERATURE = BUILDER
            .comment("Unassisted crucible temperature ceiling in Celsius.").defineInRange("crucibleBaseTemperature", 800, 21, 5000);
    public static final ModConfigSpec.IntValue CRUCIBLE_BOOST_TEMPERATURE = BUILDER
            .comment("Bellows-assisted temperature ceiling in Celsius; never below the base ceiling.").defineInRange("crucibleBoostTemperature", 1150, 21, 5000);
    public static final ModConfigSpec.DoubleValue CRUCIBLE_HEATING_RATE = BUILDER
            .comment("Crucible temperature rise per tick in Celsius.").defineInRange("crucibleHeatingRate", 1, 0.01, 100);
    public static final ModConfigSpec.DoubleValue STATION_COOLING_RATE = BUILDER
            .comment("Idle crucible cooling per tick in Celsius.").defineInRange("stationCoolingRate", 0.25, 0.01, 100);
    public static final ModConfigSpec.IntValue KILN_HEATING_TICKS = BUILDER
            .comment("Ticks to heat one kiln workpiece from ambient to its maximum; 600 ticks is 30 seconds.")
            .defineInRange("kilnHeatingTicks", 600, 20, 72000);
    public static final ModConfigSpec.IntValue BELLOWS_CAPACITY = BUILDER
            .comment("Compressed air in mB.").worldRestart().defineInRange("bellowsCapacity", 500, 1, 10000);
    public static final ModConfigSpec.IntValue AIR_PIPE_CAPACITY = BUILDER
            .comment("Compressed air in mB.").worldRestart().defineInRange("airPipeCapacity", 100, 1, 10000);
    public static final ModConfigSpec.IntValue SMELTER_AIR_CAPACITY = BUILDER
            .comment("Compressed air in mB.").worldRestart().defineInRange("smelterAirCapacity", 250, 1, 10000);
    public static final ModConfigSpec.IntValue BELLOWS_PRODUCTION = BUILDER
            .comment("Compressed air in mB.").defineInRange("bellowsProduction", 250, 1, 10000);
    public static final ModConfigSpec.IntValue AIR_USE_LOW = BUILDER
            .comment("Air demand in mB/s.").defineInRange("airUseLow", 4, 1, 10000);
    public static final ModConfigSpec.IntValue AIR_USE_MEDIUM = BUILDER
            .comment("Air demand in mB/s.").defineInRange("airUseMedium", 6, 1, 10000);
    public static final ModConfigSpec.IntValue AIR_USE_HIGH = BUILDER
            .comment("Air demand in mB/s.").defineInRange("airUseHigh", 10, 1, 10000);
    public static final ModConfigSpec.IntValue BELLOWS_COOLDOWN_TICKS = BUILDER
            .comment("Minimum time between successful blows on one pair of bellows.").defineInRange("bellowsCooldownTicks", 20, 1, 1200);
    public static final ModConfigSpec.IntValue BELLOWS_FOOD_COST = BUILDER
            .comment("Food points charged per successful survival blow; one point is half a hunger icon.").defineInRange("bellowsFoodCost", 1, 0, 20);
    public static final ModConfigSpec.BooleanValue ENABLE_AMBIENT_COOLING = BUILDER
            .comment("Sample biome warmth as a bounded air cooling multiplier; terminal temperature remains 20 C.")
            .define("enableAmbientCooling", true);
    public static final ModConfigSpec.BooleanValue REQUIRE_HEAT_PROTECTION = BUILDER
            .comment("Master switch for hot pickup protection and inventory burns.")
            .define("requireHeatProtection", true);
    public static final ModConfigSpec.IntValue HOT_HANDLING_THRESHOLD = BUILDER
            .defineInRange("hotHandlingThresholdCelsius", 500, 21, 5000);
    public static final ModConfigSpec.IntValue MORTAR_TAP_MIN = BUILDER
            .defineInRange("mortarTapMin", 1, 1, 20);
    public static final ModConfigSpec.IntValue MORTAR_TAP_MAX = BUILDER
            .defineInRange("mortarTapMax", 20, 1, 20);
    public static final ModConfigSpec.BooleanValue REQUIRE_TONGS_FOR_PICKUP = BUILDER
            .comment("Restrict bare hot pickup. Empty tongs can still capture hot workpieces when disabled.")
            .define("requireTongsForPickup", true);
    public static final ModConfigSpec.IntValue BURN_INTERVAL_TICKS = BUILDER
            .defineInRange("burnIntervalTicks", 20, 10, 1200);
    public static final ModConfigSpec.DoubleValue BURN_DAMAGE_MULTIPLIER = BUILDER
            .defineInRange("burnDamageMultiplier", 1.0, 0.0, 10.0);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private FirstworksConfig() {}
}
