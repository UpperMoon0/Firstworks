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
    private Integer color;
    private int hidden;
    private JsonObject enchantments, stored;
    int damage = -1;

    CoolingPatch(JsonObject components) {
        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            JsonElement value = entry.getValue();
            switch (entry.getKey()) {
                case "minecraft:max_stack_size": break; // Checked against the entire batch by CoolingRule.
                case "minecraft:repair_cost":
                    int cost = integer(value);
                    if (cost < 0) throw new JsonParseException("Negative repair cost");
                    tags.addProperty("RepairCost", cost);
                    break;
                case "minecraft:dyed_color":
                    color = integer(value.isJsonObject() ? value.getAsJsonObject().get("rgb") : value);
                    if (color < 0 || color > 0xffffff) throw new JsonParseException("Invalid dye color");
                    hide(value, 64);
                    break;
                case "minecraft:hide_additional_tooltip":
                    if (!value.getAsJsonObject().entrySet().isEmpty()) throw new JsonParseException("Expected empty options");
                    hidden |= 32;
                    break;
                case "minecraft:enchantments":
                case "minecraft:stored_enchantments":
                    JsonObject levels = value.getAsJsonObject();
                    if (levels.has("levels")) {
                        hide(value, 1);
                        levels = levels.getAsJsonObject("levels");
                    }
                    if (entry.getKey().equals("minecraft:enchantments")) enchantments = levels;
                    else stored = levels;
                    break;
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
                    if (options.entrySet().size() > (options.has("show_in_tooltip") ? 1 : 0))
                        throw new JsonParseException("Unknown unbreakable options");
                    hide(value, 4);
                    tags.addProperty("Unbreakable", true);
                    break;
                case "minecraft:custom_data":
                    for (Map.Entry<String, JsonElement> field : value.getAsJsonObject().entrySet()) {
                        String key = field.getKey();
                        if (key.startsWith("Firstworks")) continue;
                        if (key.equals("Damage") || key.equals("display") || key.equals("Unbreakable")
                                || key.equals("CustomModelData") || key.equals("RepairCost") || key.equals("HideFlags")
                                || key.equals("ench") || key.equals("Enchantments") || key.equals("StoredEnchantments"))
                            throw new JsonParseException("Use the corresponding item component for " + key);
                        custom.add(key, field.getValue());
                    }
                    break;
                default: throw new JsonParseException("Unsupported cooling result component " + entry.getKey());
            }
        }
    }

    private void hide(JsonElement value, int bit) {
        if (value.isJsonObject() && value.getAsJsonObject().has("show_in_tooltip")
                && !value.getAsJsonObject().get("show_in_tooltip").getAsBoolean()) hidden |= bit;
    }

    private static JsonArray enchantments(JsonObject levels, java.util.function.ToIntFunction<String> numeric) {
        JsonArray list = new JsonArray();
        for (Map.Entry<String, JsonElement> entry : levels.entrySet()) {
            int level = integer(entry.getValue());
            if (level < 0 || level > 255 || !entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9_/.-]+"))
                throw new JsonParseException("Invalid enchantment " + entry.getKey());
            JsonObject tag = new JsonObject();
            if (numeric == null) tag.addProperty("id", entry.getKey());
            else {
                int id = numeric.applyAsInt(entry.getKey());
                if (id < 0) throw new JsonParseException("Missing enchantment " + entry.getKey());
                tag.addProperty("id", id);
            }
            tag.addProperty("lvl", level);
            list.add(tag);
        }
        return list;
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
        return nbt(legacy, legacy ? key -> -1 : null);
    }

    String nbt(boolean legacy, java.util.function.ToIntFunction<String> numeric) {
        if (legacy && tags.has("CustomModelData"))
            throw new JsonParseException("1.12.2 has no CustomModelData");
        JsonObject result = new JsonObject();
        custom.entrySet().forEach(field -> result.add(field.getKey(), field.getValue()));
        tags.entrySet().forEach(field -> result.add(field.getKey(), field.getValue()));
        if (hidden != 0) result.addProperty("HideFlags", hidden);
        if (enchantments != null) result.add(legacy ? "ench" : "Enchantments", enchantments(enchantments, numeric));
        if (stored != null) result.add("StoredEnchantments", enchantments(stored, numeric));
        JsonObject display = new JsonObject();
        if (color != null) display.addProperty("color", color);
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
