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
    String catalyst;
    int minimum;
    String[] actions;

    ProcessSpec(String kind, JsonObject data) {
        this(kind, data, false);
    }

    ProcessSpec(String kind, JsonObject data, boolean nativeComponents) {
        this.kind = kind;
        this.data = data;
        if (kind.equals("cooling_treatment")) {
            cooling = new CoolingRule(data, nativeComponents);
            barrel = null;
            manual = null;
            tag = false;
            ingredient = null;
            return;
        }
        cooling = null;
        JsonObject input = data.getAsJsonObject("ingredient");
        tag = input.has("tag");
        if (tag == input.has("item")) throw new JsonParseException("Specify one item or tag");
        ingredient = id(input, tag ? "tag" : "item");
        int cost = number(data, "input_count", 1, 64);
        boolean brew = data.has("output_fluid");
        JsonObject output = data.getAsJsonObject("result");
        if (brew == (output != null)) throw new JsonParseException("Specify one output");
        String result = brew ? id(data, "output_fluid") : id(output, "id");
        int amount = brew ? number(data, "output_fluid_amount", 0, 4000) : number(output, "count", 1, 64);
        if (kind.equals("barrel_processing")) {
            boolean tannin = id(data, "fluid").equals("firstworks:tannin_solution");
            int volume = number(data, "fluid_amount", 0, 4000);
            if ((!tannin && !id(data, "fluid").equals("minecraft:water")) || !data.get("sealed").getAsBoolean()
                    || (brew && (tannin || amount != volume || !result.equals("firstworks:tannin_solution"))))
                throw new JsonParseException("Unsupported barrel fluid conversion");
            barrel = new BarrelRule(ingredient, cost, volume, tannin, result, amount, ticks(data, "duration"), brew);
            manual = null;
            return;
        }
        barrel = null;
        if (brew) throw new JsonParseException("Only barrels produce fluid");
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
                work = ticks(data, "duration");
                break;
            case "brick_molding":
                station = "brick_mold";
                work = ticks(data, "presses");
                break;
            case "quern_grinding":
                station = "quern";
                work = ticks(data, "work");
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
                JsonArray steps = data.getAsJsonArray("processing");
                if (steps.size() != 2 || !"crush".equals(steps.get(0).getAsJsonObject().get("action").getAsString())
                        || !"grind".equals(steps.get(1).getAsJsonObject().get("action").getAsString()))
                    throw new JsonParseException("Expected crush followed by grind");
                crushes = ticks(steps.get(0).getAsJsonObject(), "count");
                work = ticks(steps.get(1).getAsJsonObject(), "duration");
                break;
            default: throw new JsonParseException("Unknown processing type " + kind);
        }
        manual = new ManualRecipe(station, ingredient, cost, result, amount, crushes, work);
        if (kind.equals("workshop_processing")) {
            manual.catalystCount = number(data, "catalyst_count", 1, 64);
            manual.consumeCatalyst = data.has("consume_catalyst") && data.get("consume_catalyst").getAsBoolean();
            if (data.has("catalyst")) {
                JsonObject extra = data.getAsJsonObject("catalyst");
                manual.catalystTag = extra.has("tag");
                if (extra.has("item") == manual.catalystTag) throw new JsonParseException("Expected one catalyst item or tag");
                catalyst = id(extra, manual.catalystTag ? "tag" : "item");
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

    private static int ticks(JsonObject object, String key) {
        return number(object, key, 0, 10000000);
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
