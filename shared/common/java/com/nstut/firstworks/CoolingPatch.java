package com.nstut.firstworks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.Map;

/** Translate the portable subset of item components into the pre-component stack tag. */
final class CoolingPatch {
    private final JsonObject tags = new JsonObject();
    private final JsonObject custom = new JsonObject();
    private final JsonArray lore = new JsonArray();
    private String name;
    int damage = -1;

    CoolingPatch(JsonObject components) {
        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            JsonElement value = entry.getValue();
            switch (entry.getKey()) {
                case "minecraft:max_stack_size": break; // Checked against the entire batch by CoolingRule.
                case "minecraft:damage":
                    damage = integer(value);
                    if (damage < 0) throw new JsonParseException("Negative damage");
                    break;
                case "minecraft:custom_model_data":
                    tags.addProperty("CustomModelData", integer(value));
                    break;
                case "minecraft:custom_name":
                    name = text(value);
                    break;
                case "minecraft:lore":
                    if (!value.isJsonArray() || value.getAsJsonArray().size() > 256)
                        throw new JsonParseException("Invalid item lore");
                    for (JsonElement line : value.getAsJsonArray()) lore.add(new com.google.gson.JsonPrimitive(text(line)));
                    break;
                case "minecraft:unbreakable":
                    JsonObject options = value.getAsJsonObject();
                    if (options.entrySet().size() > 0)
                        throw new JsonParseException("Unbreakable tooltip options are unavailable");
                    tags.addProperty("Unbreakable", true);
                    break;
                case "minecraft:custom_data":
                    for (Map.Entry<String, JsonElement> field : value.getAsJsonObject().entrySet()) {
                        String key = field.getKey();
                        if (key.startsWith("Firstworks")) continue;
                        if (key.equals("Damage") || key.equals("display") || key.equals("Unbreakable")
                                || key.equals("CustomModelData"))
                            throw new JsonParseException("Use the corresponding item component for " + key);
                        custom.add(key, field.getValue());
                    }
                    break;
                default: throw new JsonParseException("Unsupported cooling result component " + entry.getKey());
            }
        }
    }

    private static int integer(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new JsonParseException("Expected integer");
        return value.getAsBigDecimal().intValueExact();
    }

    private static String text(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new JsonParseException("Expected plain text");
        return value.getAsString();
    }

    String nbt(boolean legacy) {
        if (legacy && tags.has("CustomModelData"))
            throw new JsonParseException("1.12.2 has no CustomModelData");
        JsonObject result = new JsonObject();
        custom.entrySet().forEach(field -> result.add(field.getKey(), field.getValue()));
        tags.entrySet().forEach(field -> result.add(field.getKey(), field.getValue()));
        JsonObject display = new JsonObject();
        if (name != null) display.addProperty("Name", legacy ? name : new com.google.gson.JsonPrimitive(name).toString());
        if (lore.size() > 0) {
            JsonArray lines = new JsonArray();
            for (JsonElement line : lore) lines.add(legacy ? line : new com.google.gson.JsonPrimitive(line.toString()));
            display.add("Lore", lines);
        }
        if (!display.entrySet().isEmpty()) result.add("display", display);
        return result.toString();
    }
}
