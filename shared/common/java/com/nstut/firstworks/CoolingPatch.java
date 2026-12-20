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
    private JsonElement name;
    private JsonArray modifiers;
    private JsonObject potion;
    private static final com.google.gson.Gson JSON = new com.google.gson.GsonBuilder().disableHtmlEscaping().create();
    private Integer color, mapColor;
    private int hidden;
    private JsonObject enchantments, stored;
    int damage = -1, mapId = -1;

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
                case "minecraft:attribute_modifiers":
                    modifiers = value.isJsonObject() ? value.getAsJsonObject().getAsJsonArray("modifiers") : value.getAsJsonArray();
                    if (modifiers == null) throw new JsonParseException("Missing modifiers");
                    hide(value, 2);
                    break;
                case "minecraft:potion_contents":
                    potion = new JsonObject();
                    if (value.isJsonPrimitive()) potion.add("potion", value);
                    else potion = value.getAsJsonObject();
                    break;
                case "minecraft:map_color":
                    mapColor = integer(value);
                    break;
                case "minecraft:map_id":
                    mapId = integer(value);
                    if (mapId < 0) throw new JsonParseException("Invalid map ID");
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
                    for (JsonElement line : value.getAsJsonArray()) lore.add(text(line));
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
                                || key.equals("AttributeModifiers") || key.equals("CustomPotionEffects")
                                || key.equals("Potion") || key.equals("CustomPotionColor") || key.equals("map")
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

    private static JsonElement text(JsonElement value) {
        if (value == null || value.isJsonNull() || value.isJsonPrimitive() && !value.getAsJsonPrimitive().isString())
            throw new JsonParseException("Expected text component");
        return value;
    }

    private static String displayText(JsonElement value, boolean legacy, java.util.function.Function<String, String> parse) {
        if (legacy && value.isJsonPrimitive()) return value.getAsString();
        String json = JSON.toJson(value);
        return legacy ? parse.apply(json) : json;
    }

    private static JsonArray attributes(JsonArray input, boolean legacy) {
        JsonArray list = new JsonArray();
        for (JsonElement element : input) {
            JsonObject modifier = element.getAsJsonObject();
            String type = ProcessSpec.id(modifier, "type");
            String id = ProcessSpec.id(modifier, "id");
            String operation = modifier.get("operation").getAsString();
            int op = java.util.Arrays.asList("add_value", "add_multiplied_base", "add_multiplied_total").indexOf(operation);
            double amount = modifier.get("amount").getAsDouble();
            if (op < 0 || !Double.isFinite(amount)) throw new JsonParseException("Invalid attribute modifier");
            String group = modifier.has("slot") ? modifier.get("slot").getAsString() : "any";
            String[] slots = group.equals("hand") ? new String[]{"mainhand", "offhand"}
                    : group.equals("armor") ? new String[]{"feet", "legs", "chest", "head"} : new String[]{group};
            for (String slot : slots) {
                if (!slot.matches("any|mainhand|offhand|feet|legs|chest|head"))
                    throw new JsonParseException("Unsupported equipment slot " + slot);
                JsonObject tag = new JsonObject();
                tag.addProperty("AttributeName", attributeName(type, legacy));
                tag.addProperty("Name", id);
                tag.addProperty("Operation", op);
                tag.addProperty("Amount", amount);
                if (!slot.equals("any")) tag.addProperty("Slot", slot);
                list.add(tag);
            }
        }
        return list;
    }

    private static String attributeName(String key, boolean legacy) {
        if (!key.startsWith("minecraft:")) return key;
        String path = key.substring(10);
        if (!path.contains(".")) path = "generic." + path;
        if (!legacy) return "minecraft:" + path;
        StringBuilder result = new StringBuilder();
        boolean upper = false;
        for (char c : path.toCharArray()) {
            if (c != '_') result.append(upper ? Character.toUpperCase(c) : c);
            upper = c == '_';
        }
        return result.toString();
    }

    private static void potions(JsonObject result, JsonObject contents, boolean legacy) {
        if (contents.has("potion")) result.addProperty("Potion", ProcessSpec.id(contents, "potion"));
        if (contents.has("custom_color")) result.addProperty("CustomPotionColor", integer(contents.get("custom_color")));
        if (!contents.has("custom_effects")) return;
        JsonArray list = new JsonArray();
        for (JsonElement element : contents.getAsJsonArray("custom_effects")) {
            JsonObject effect = element.getAsJsonObject();
            JsonObject tag = new JsonObject();
            tag.addProperty("Id", ProcessSpec.id(effect, "id"));
            int amplifier = effect.has("amplifier") ? integer(effect.get("amplifier")) : 0;
            if (amplifier < 0 || amplifier > 127) throw new JsonParseException("Unrepresentable potion amplifier");
            tag.addProperty("Amplifier", amplifier);
            tag.addProperty("Duration", effect.has("duration") ? integer(effect.get("duration")) : 0);
            tag.addProperty("Ambient", effect.has("ambient") && effect.get("ambient").getAsBoolean());
            boolean particles = !effect.has("show_particles") || effect.get("show_particles").getAsBoolean();
            tag.addProperty("ShowParticles", particles);
            if (!legacy) tag.addProperty("ShowIcon", effect.has("show_icon") ? effect.get("show_icon").getAsBoolean() : particles);
            list.add(tag);
        }
        result.add("CustomPotionEffects", list);
    }

    String nbt(boolean legacy) {
        return nbt(legacy, legacy ? key -> -1 : null);
    }

    String nbt(boolean legacy, java.util.function.ToIntFunction<String> numeric) {
        return nbt(legacy, numeric, json -> { throw new JsonParseException("Missing legacy text renderer"); });
    }

    String nbt(boolean legacy, java.util.function.ToIntFunction<String> numeric,
               java.util.function.Function<String, String> parse) {
        if (legacy && mapId >= 0 && (mapId > Short.MAX_VALUE || damage >= 0))
            throw new JsonParseException("1.12.2 map IDs must fit in the stack metadata field");
        if (legacy && tags.has("CustomModelData"))
            throw new JsonParseException("1.12.2 has no CustomModelData");
        JsonObject result = new JsonObject();
        custom.entrySet().forEach(field -> result.add(field.getKey(), field.getValue()));
        tags.entrySet().forEach(field -> result.add(field.getKey(), field.getValue()));
        if (!legacy && mapId >= 0) result.addProperty("map", mapId);
        if (hidden != 0) result.addProperty("HideFlags", hidden);
        if (enchantments != null) result.add(legacy ? "ench" : "Enchantments", enchantments(enchantments, numeric));
        if (stored != null) result.add("StoredEnchantments", enchantments(stored, numeric));
        if (modifiers != null) result.add("AttributeModifiers", attributes(modifiers, legacy));
        if (potion != null) potions(result, potion, legacy);
        JsonObject display = new JsonObject();
        if (mapColor != null) display.addProperty("MapColor", mapColor);
        if (color != null) display.addProperty("color", color);
        if (name != null) display.addProperty("Name", displayText(name, legacy, parse));
        if (lore.size() > 0) {
            JsonArray lines = new JsonArray();
            for (JsonElement line : lore) lines.add(new com.google.gson.JsonPrimitive(displayText(line, legacy, parse)));
            display.add("Lore", lines);
        }
        if (!display.entrySet().isEmpty()) result.add("display", display);
        return JSON.toJson(result);
    }
}
