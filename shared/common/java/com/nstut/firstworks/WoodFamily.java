package com.nstut.firstworks;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Map;
import java.util.function.BiConsumer;

/** Startup script family shared by the registry and resource adapters. */
final class WoodFamily {
    final String id, planks, slab, log, stripped, wood, side, top, frame, label;
    final boolean recipes;
    private static final Map<String, WoodFamily> LOGS = new java.util.concurrent.ConcurrentHashMap<>();

    static String barkName(String id) {
        if (id == null || id.isEmpty()) return "Oak";
        for (WoodFamily family : LOGS.values()) if (family.id.equals(id)) return family.label;
        return title(id.substring(id.indexOf(':') + 1));
    }

    static String barkTexture(String id, boolean legacy) {
        for (WoodFamily family : LOGS.values()) if (family.id.equals(id)) return family.side;
        int split = id.indexOf(':');
        String namespace = split < 0 ? "minecraft" : id.substring(0, split);
        String wood = id.substring(split + 1);
        if (legacy) return namespace + ":blocks/log_" + wood;
        String suffix = wood.equals("warped") || wood.equals("crimson") ? "_stem" : wood.equals("bamboo") ? "_block" : "_log";
        return namespace + ":block/" + wood + suffix;
    }

    void register() {
        LOGS.put(log, this);
        LOGS.put(stripped, this);
    }

    static boolean canStrip(String key) {
        WoodFamily family = LOGS.get(key);
        if (family != null && !family.log.equals(family.stripped)) return key.equals(family.log);
        String path = key.substring(key.indexOf(':') + 1);
        return !path.startsWith("stripped_") && (path.endsWith("_log") || path.endsWith("_wood")
                || path.endsWith("_stem") || path.endsWith("_hyphae") || path.equals("bamboo_block"));
    }

    static String bark(String original, String current) {
        if (original.equals(current) || !canStrip(original)) return null;
        WoodFamily family = LOGS.get(original);
        int split = original.indexOf(':') + 1;
        String namespace = original.substring(0, split);
        String path = original.substring(split);
        String target = family != null && !family.stripped.equals(original)
                ? family.stripped : namespace + "stripped_" + path;
        if (!current.equals(target)) return null;
        if (family != null) return family.id;
        return (namespace.equals("minecraft:") ? "" : namespace) + path.substring(0, path.lastIndexOf('_'));
    }

    WoodFamily(String id, Map<?, ?> values) {
        this.id = identifier(id);
        planks = identifier(value(values, "planks", ""));
        slab = identifier(value(values, "slab", ""));
        log = identifier(value(values, "log", ""));
        stripped = identifier(value(values, "strippedLog", log));
        wood = identifier(value(values, "plankTexture", texture(planks)));
        side = identifier(value(values, "logTexture", texture(log)));
        top = identifier(value(values, "logTopTexture", side + "_top"));
        frame = identifier(value(values, "strippedLogTexture", stripped.equals(log) ? side : texture(stripped)));
        label = value(values, "displayName", title(this.id.substring(this.id.indexOf(':') + 1)));
        recipes = Boolean.parseBoolean(value(values, "recipes", "true"));
    }

    private static String identifier(String id) {
        if (!id.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+") || id.contains("..") || id.contains("//"))
            throw new IllegalArgumentException("Invalid wood identifier " + id);
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private static String value(Map<?, ?> values, String key, String fallback) {
        Object value = values.get(key);
        return value == null || value.toString().trim().isEmpty() ? fallback : value.toString();
    }

    private static String title(String name) {
        StringBuilder text = new StringBuilder();
        for (String word : name.split("[_/-]+")) {
            if (word.isEmpty()) continue;
            if (text.length() > 0) text.append(' ');
            text.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return text.toString();
    }

    private static String texture(String block) { return block.replace(":", ":block/"); }

    private static JsonObject property(String key, String value) {
        JsonObject json = new JsonObject();
        json.addProperty(key, value);
        return json;
    }

    static void tags(Iterable<String> families, boolean modern, BiConsumer<String, JsonObject> emit) {
        for (String station : new String[]{"loom", "barrel"}) {
            JsonArray values = new JsonArray();
            for (String id : families) values.add(new JsonPrimitive(id + "_" + station));
            if (values.size() == 0) continue;
            JsonObject tag = new JsonObject();
            tag.addProperty("replace", false);
            tag.add("values", values);
            for (String registry : new String[]{"item", "block"})
                emit.accept("tags/" + registry + (modern ? "/" : "s/") + station + "s", tag);
        }
    }

    JsonObject loot(String block) {
        JsonObject entry = property("type", "minecraft:item");
        entry.addProperty("name", block);
        JsonArray entries = new JsonArray();
        entries.add(entry);
        JsonArray conditions = new JsonArray();
        conditions.add(property("condition", "minecraft:survives_explosion"));
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1);
        pool.add("entries", entries);
        pool.add("conditions", conditions);
        JsonArray pools = new JsonArray();
        pools.add(pool);
        JsonObject table = property("type", "minecraft:block");
        table.add("pools", pools);
        return table;
    }

    JsonObject recipe(String block, boolean loom, boolean modern) {
        JsonObject json = property("type", "minecraft:crafting_shaped");
        JsonArray pattern = new JsonArray();
        for (String row : loom ? new String[]{"PRP", "SPS", "P P"} : new String[]{"SPS", "PRP", "SPS"})
            pattern.add(new JsonPrimitive(row));
        json.add("pattern", pattern);
        JsonObject keys = new JsonObject();
        keys.add("P", modern ? new JsonPrimitive(planks) : property("item", planks));
        keys.add("S", modern ? new JsonPrimitive(slab) : property("item", slab));
        keys.add("R", loom
                ? (modern ? new JsonPrimitive("firstworks:rope") : property("item", "firstworks:rope"))
                : (modern ? new JsonPrimitive("#firstworks:primitive_bindings") : property("tag", "firstworks:primitive_bindings")));
        json.add("key", keys);
        json.add("result", property(modern ? "id" : "item", block));
        return json;
    }

    void assets(String block, boolean loom, boolean modern, BiConsumer<String, JsonObject> emit) {
        assets(block, loom, modern, false, emit);
    }

    void assets(String block, boolean loom, boolean modern, boolean legacy, BiConsumer<String, JsonObject> emit) {
        String path = block.substring(block.indexOf(':') + 1);
        String parent = texture(block);
        JsonObject variants = new JsonObject();
        for (int step = 0; step < (loom ? (legacy ? 4 : 9) : 2); step++) {
            String suffix = loom ? (step == 0 ? "" : "_" + step) : (step == 0 ? "_open" : "_sealed");
            String template = loom ? "loom_frame_template" : "barrel" + suffix + "_template";
            JsonObject model = property("parent", "firstworks:block/" + template);
            JsonObject textures = property("wood", wood);
            if (loom) {
                textures.addProperty("log", frame);
                textures.addProperty("thread", legacy ? "minecraft:blocks/wool_colored_white" : "minecraft:block/white_wool");
            } else if (step == 1) {
                textures.addProperty("log", side);
                textures.addProperty("log_top", top);
            }
            model.add("textures", textures);
            emit.accept("models/block/" + path + suffix, model);
            if (loom) {
                int angle = 0;
                for (String face : new String[]{"north", "east", "south", "west"}) {
                    JsonObject entry = property("model", (legacy ? block : parent) + suffix);
                    if (angle > 0) entry.addProperty("y", angle);
                    variants.add("facing=" + face + ",shuttle=" + step, entry);
                    angle += 90;
                }
            } else variants.add("sealed=" + (step == 1), property("model", (legacy ? block : parent) + suffix));
        }
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        emit.accept("blockstates/" + path, state);
        emit.accept("models/item/" + path, property("parent", parent + (loom ? "" : "_open")));
        if (modern) {
            JsonObject item = new JsonObject();
            JsonObject model = property("type", "minecraft:model");
            model.addProperty("model", block.replace(":", ":item/"));
            item.add("model", model);
            emit.accept("items/" + path, item);
        }
    }
}
