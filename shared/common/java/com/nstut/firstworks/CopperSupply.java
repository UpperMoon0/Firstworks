package com.nstut.firstworks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Properties;

/** Startup registry choices for versions before vanilla copper. */
final class CopperSupply {
    static final String RAW = "firstworks:raw_copper";
    static final String INGOT = "firstworks:copper_ingot";
    static volatile CopperSupply active = new CopperSupply(new Properties());

    final String raw, ingot;
    final boolean generateOre;

    CopperSupply(Properties config) {
        raw = provider(config, "rawCopperItem", RAW);
        ingot = provider(config, "copperIngotItem", INGOT);
        if (raw.equals(ingot)) throw new IllegalArgumentException("Raw copper and copper ingot must be distinct");
        generateOre = PortSettings.flag(config, "generateCopperOre", true) && RAW.equals(raw);
    }

    private static String provider(Properties config, String key, String fallback) {
        String id = config.getProperty(key, fallback).trim();
        if (id.isEmpty() || id.equals(fallback)) return fallback;
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || id.startsWith("firstworks:") || id.equals("minecraft:air"))
            throw new IllegalArgumentException("Invalid external copper item for " + key + " = " + id);
        return id;
    }

    boolean registers(String path) {
        if (path.equals("raw_copper") || path.equals("copper_ore")) return RAW.equals(raw);
        return !path.equals("copper_ingot") || INGOT.equals(ingot);
    }

    void validate(java.util.function.Predicate<String> available) {
        for (String id : new String[]{raw, ingot})
            if (!available.test(id)) throw new IllegalStateException("Missing copper item " + id
                    + ". Check rawCopperItem and copperIngotItem in config/firstworks.properties");
    }

    // Only substitute literal references. Leave pack-provided tags, conditions and stack data intact.
    void resolve(JsonObject recipe) {
        replace(recipe.get("ingredient"), "item");
        replace(recipe.get("result"), "id");
    }

    private void replace(JsonElement node, String field) {
        if (node == null || !node.isJsonObject()) return;
        JsonObject object = node.getAsJsonObject();
        if (!object.has(field) || !object.get(field).isJsonPrimitive()) return;
        String id = object.get(field).getAsString();
        if (RAW.equals(id)) object.addProperty(field, raw);
        if (INGOT.equals(id)) object.addProperty(field, ingot);
    }
}
