package com.nstut.firstworks;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

final class ProcessSpec {
    static final String[] TYPES = {"barrel_processing", "mortar_grinding", "brick_molding",
            "quern_grinding", "workshop_processing", "loom_weaving", "spinning", "cooling_treatment"};
    final String kind;
    final JsonObject data;
    final String ingredient;
    final boolean tag;
    final BarrelRule barrel;
    final CoolingRule cooling;
    final ManualRecipe manual;
    ProcessIngredient input, extra;
    String catalyst;
    int minimum;
    String[] actions;

    static ProcessSpec bundled(String json) {
        JsonObject data = new com.google.gson.Gson().fromJson(json, JsonObject.class);
        return new ProcessSpec(data.get("type").getAsString().substring("firstworks:".length()), data);
    }

    ProcessSpec(String kind, JsonObject data) {
        this(kind, data, false);
    }

    ProcessSpec(String kind, JsonObject data, boolean nativeComponents) {
        this.kind = kind;
        this.data = data;
        if (kind.equals("cooling_treatment")) {
            cooling = new CoolingRule(data, nativeComponents);
            input = cooling.input;
            barrel = null;
            manual = null;
            tag = false;
            ingredient = null;
            return;
        }
        cooling = null;
        input = new ProcessIngredient(data.get("ingredient"));
        tag = input.dynamic;
        ingredient = input.first;
        int cost = number(data, "input_count", 1, 64);
        JsonObject output = data.getAsJsonObject("result");
        String fluid = data.has("output_fluid") ? id(data, "output_fluid") : null;
        if ("minecraft:empty".equals(fluid)) fluid = null;
        if (fluid == null && output == null) throw new JsonParseException("Missing output");
        String result = output == null ? fluid : id(output, "id");
        int amount = output == null ? 1 : number(output, "count", 1, 64);
        if (kind.equals("barrel_processing")) {
            String liquid = data.get("fluid").getAsString();
            if (!liquid.matches("#?[a-z0-9_.-]+:[a-z0-9_/.-]+")) throw new JsonParseException("Invalid fluid");
            int volume = number(data, "fluid_amount", 0, 4000);
            int produced = bounded(data, "output_fluid_amount", 0, 0, 4000);
            if ((fluid != null) != (produced > 0)) throw new JsonParseException("Invalid fluid output amount");
            barrel = new BarrelRule(ingredient, cost, volume, liquid, result, amount,
                    number(data, "duration", 200, Integer.MAX_VALUE), !data.has("sealed") || data.get("sealed").getAsBoolean(),
                    fluid, produced, output != null);
            if (data.has("byproduct")) {
                JsonObject bonus = data.getAsJsonObject("byproduct");
                barrel.byproduct = id(bonus, "id");
                barrel.bonusCount = number(bonus, "count", 1, 64);
                barrel.bonusChance = data.has("byproduct_chance") ? data.get("byproduct_chance").getAsFloat() : 1F;
                if (output == null || !(barrel.bonusChance > 0 && barrel.bonusChance <= 1))
                    throw new JsonParseException("Byproducts require a result and a chance in (0, 1]");
            }
            manual = null;
            return;
        }
        barrel = null;
        if (fluid != null) throw new JsonParseException("Only barrels produce fluid");
        int[] stages = null;
        String station;
        int work;
        int crushes = 0;
        switch (kind) {
            case "loom_weaving":
                station = "loom";
                work = number(data, "strokes", 16, 64);
                if (data.has("weaving"))
                    work = number(data.getAsJsonObject("weaving"), "passes", work, 64);
                break;
            case "spinning":
                station = "hand_spindle";
                work = number(data, "duration", 32, Integer.MAX_VALUE);
                break;
            case "brick_molding":
                station = "brick_mold";
                work = number(data, "presses", 1, 64);
                break;
            case "quern_grinding":
                station = "quern";
                work = number(data, "work", 60, 72000);
                break;
            case "workshop_processing":
                station = data.get("station").getAsString();
                if (station.equals("crucible_furnace")) {
                    minimum = bounded(data, "required_temperature", 1085, 0, 5000);
                } else if (station.equals("stone_anvil") && data.has("forge")) {
                    JsonObject forge = data.getAsJsonObject("forge");
                    minimum = bounded(forge, "minimum_temperature", 500, 0, 5000);
                    JsonArray sequence = forge.getAsJsonArray("actions");
                    if (sequence.size() == 0 || sequence.size() > 64)
                        throw new JsonParseException("Invalid anvil recipe");
                    actions = new String[sequence.size()];
                    for (int i = 0; i < sequence.size(); ++i) {
                        actions[i] = sequence.get(i).getAsString();
                        if (!actions[i].matches("flatten|draw|bend")) throw new JsonParseException("Invalid action");
                    }
                } else if (!station.equals("pottery_wheel") && !station.equals("stone_anvil"))
                    throw new JsonParseException("Unknown workshop " + station);
                if (data.has("forge") && !station.equals("stone_anvil"))
                    throw new JsonParseException("Forge data requires a stone anvil");
                if (data.has("result_heat") && !data.get("result_heat").getAsString().matches("station|none"))
                    throw new JsonParseException("Invalid result heat");
                work = number(data, "work", 20, 72000);
                break;
            case "mortar_grinding":
                station = "mortar_and_pestle";
                work = number(data, "duration", 40, 72000);
                JsonArray steps = data.getAsJsonArray("processing");
                if (steps == null || steps.size() == 0) break;
                if (steps.size() > 16) throw new JsonParseException("Too many mortar stages");
                stages = new int[steps.size()];
                work = 0;
                for (int i = 0; i < stages.length; i++) {
                    JsonObject step = steps.get(i).getAsJsonObject();
                    int hits = bounded(step, "count", 0, 0, 64);
                    int duration = bounded(step, "duration", 0, 0, 72000);
                    String action = step.get("action").getAsString();
                    if ("crush".equals(action) && hits > 0 && duration == 0) crushes += hits;
                    else if ("grind".equals(action) && duration > 0 && hits == 0) work += duration;
                    else throw new JsonParseException("Invalid mortar stage");
                    stages[i] = hits - duration;
                }
                break;
            default: throw new JsonParseException("Unknown processing type " + kind);
        }
        manual = new ManualRecipe(station, ingredient, cost, result, amount, crushes, work);
        manual.mortarStages = stages;
        if (kind.equals("workshop_processing")) {
            manual.catalystCount = number(data, "catalyst_count", 1, 64);
            manual.consumeCatalyst = data.has("consume_catalyst") && data.get("consume_catalyst").getAsBoolean();
            if (data.has("catalyst")) {
                extra = new ProcessIngredient(data.get("catalyst"));
                manual.catalystTag = extra.dynamic;
                catalyst = extra.first;
                manual.catalyst = catalyst;
            } else if (manual.consumeCatalyst || manual.catalystCount != 1)
                throw new JsonParseException("Catalyst properties require a catalyst");
        }
        if (station.equals("loom") && data.has("weaving")) {
            JsonObject weaving = data.getAsJsonObject("weaving");
            if (weaving.has("pattern")) {
                JsonArray pattern = weaving.getAsJsonArray("pattern");
                if (pattern.size() < 1 || pattern.size() > 16)
                    throw new JsonParseException("Expected 1 to 16 sheds");
                StringBuilder sheds = new StringBuilder();
                for (com.google.gson.JsonElement shed : pattern) {
                    if (!shed.isJsonPrimitive() || !("A".equals(shed.getAsString()) || "B".equals(shed.getAsString())))
                        throw new JsonParseException("Expected A or B");
                    sheds.append(shed.getAsString());
                }
                manual.pattern = sheds.toString();
            }
        }
        manual.stationHeat = !data.has("result_heat") || data.get("result_heat").getAsString().equals("station");
        manual.minimum = minimum;
        if (kind.equals("quern_grinding") || kind.equals("workshop_processing"))
            manual.priority = bounded(data, "priority", 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
        manual.actions = actions;
        if (actions != null && data.getAsJsonObject("forge").has("visual")) {
            JsonObject visual = data.getAsJsonObject("forge").getAsJsonObject("visual");
            String type = visual.has("type") ? visual.get("type").getAsString() : "deformable";
            ForgeShape shape = new ForgeShape(visual);
            if ("deformable".equals(type)) manual.shape = shape;
            else if (!"stages".equals(type)) throw new JsonParseException("Invalid forge visual type");
            if (visual.has("models")) {
                JsonArray models = visual.getAsJsonArray("models");
                if (models.size() > 65) throw new JsonParseException("Too many forge stages");
                String[] names = new String[models.size()];
                for (int i = 0; i < names.length; i++) {
                    String name = models.get(i).getAsString();
                    if (!name.contains(":")) name = "minecraft:" + name;
                    if (!ForgeStage.valid(name)) throw new JsonParseException("Invalid forge stage");
                    names[i] = name;
                }
                if ("stages".equals(type)) manual.stages = names;
            }
        }
        if (actions != null) manual.heatTicks = bounded(data.getAsJsonObject("forge"), "heat_ticks", 3600, 0, 72000);
    }

    // The incoming stack can fill either slot and stacks with the current input.
    static boolean prefersCatalyst(Iterable<ProcessSpec> recipes, String station, String item, int loaded, int extra,
                               java.util.function.BiPredicate<String, String> tags,
                               java.util.function.Predicate<ProcessIngredient> test) {
        boolean needsCatalyst = false;
        for (ProcessSpec spec : recipes) {
            if (spec.manual == null || !station.equals(spec.manual.station)
                    || !spec.input.matches(item, tags, test)) continue;
            if (loaded < spec.manual.required) return false;
            if (spec.extra != null && extra < spec.manual.catalystCount && spec.extra.matches(item, tags, test)) needsCatalyst = true;
        }
        return needsCatalyst;
    }

    boolean eligible(String station, int available, String catalystId, int amount,
                     java.util.function.BiPredicate<String, String> tags,
                     java.util.function.Predicate<ProcessIngredient> catalystTest) {
        return manual != null && station.equals(manual.station) && manual.required <= available
                && (catalystId == null || extra == null || amount >= manual.catalystCount
                && extra.matches(catalystId, tags, catalystTest));
    }

    JsonObject components() {
        if (cooling != null || !data.has("result")) return null;
        return data.getAsJsonObject("result").getAsJsonObject("components");
    }

    void bind(java.util.function.Function<JsonObject, StackPatch> decode,
              java.util.function.Function<JsonObject, NativeIngredient> loader) {
        if (input != null) input.bind(decode, loader);
        if (extra != null) extra.bind(decode, loader);
        if (components() == null) return;
        StackPatch patch = decode.apply(components());
        if (manual != null) manual.components = patch;
        if (barrel != null) barrel.components = patch;
    }

    String recipeId() {
        return barrel != null ? barrel.recipeId : manual != null ? manual.recipeId : cooling.id;
    }

    void identify(String id) {
        if (cooling != null) cooling.id = id;
        else if (barrel != null) barrel.recipeId = id;
        else manual.recipeId = id;
    }

    static String id(JsonObject object, String key) {
        String value = object.get(key).getAsString();
        if (!value.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+") || value.equals("minecraft:air"))
            throw new JsonParseException("Invalid resource " + value);
        return value;
    }

    static int number(JsonObject object, String key, int fallback, int max) {
        return bounded(object, key, fallback, 1, max);
    }

    private static int bounded(JsonObject object, String key, int fallback, int min, int max) {
        int value = object.has(key) ? object.get(key).getAsBigDecimal().intValueExact() : fallback;
        if (value < min || value > max) throw new JsonParseException("Out of range " + key);
        return value;
    }
}
