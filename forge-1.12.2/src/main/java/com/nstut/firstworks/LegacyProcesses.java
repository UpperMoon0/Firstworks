package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/** Minecraft 1.12 has no server datapacks. Load indexed defaults plus server config at startup. */
final class LegacyProcesses {
    private static final Gson GSON = new Gson();
    static LegacyProcesses active = new LegacyProcesses(null);
    private final Map<String, ProcessSpec> entries = new TreeMap<>();

    void stages(java.util.function.Consumer<String> register) {
        for (ProcessSpec spec : entries.values())
            if (spec.manual != null && spec.manual.stages != null)
                for (String name : spec.manual.stages) register.accept(name);
    }

    private static <T> T read(String name, Class<T> type) throws IOException {
        String path = "/assets/firstworks/processing/" + name + ".json";
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                LegacyProcesses.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, type);
        }
    }

    LegacyProcesses(File folder) {
        try {
            for (String name : read("index", String[].class)) add(name, read(name, JsonObject.class));
            if (folder == null || !folder.exists()) return;
            File[] files = folder.listFiles((dir, name) -> name.endsWith(".json"));
            if (files == null) throw new IOException("Cannot read " + folder);
            for (File file : files) {
                try (Reader input = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                    String name = file.getName().substring(0, file.getName().length() - 5);
                    JsonObject data = GSON.fromJson(input, JsonObject.class);
                    if (data.has("disabled") && data.get("disabled").getAsBoolean()) entries.remove(name);
                    else add(name, data);
                } catch (RuntimeException ex) {
                    throw new IllegalArgumentException("Invalid Firstworks recipe " + file, ex);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private void add(String name, JsonObject data) {
        String type = data.get("type").getAsString();
        if (!type.startsWith("firstworks:")) throw new IllegalArgumentException(type);
        ProcessSpec spec = new ProcessSpec(type.substring("firstworks:".length()), data);
        if (PortSettings.active.disabledRecipe(name)) return;
        if (spec.cooling != null && spec.cooling.patch != null) spec.cooling.patch.nbt(true);
        if (spec.manual != null && spec.manual.catalystTag)
            spec.manual.catalystMatches = key -> matchesTag(spec.catalyst, key);
        spec.identify("firstworks:" + name);
        entries.put(name, spec);
    }

    void validateOutputs() {
        for (Map.Entry<String, ProcessSpec> entry : entries.entrySet()) {
            ProcessSpec spec = entry.getValue();
            if (spec.barrel != null && spec.barrel.brewsTannin) continue;
            String output = spec.cooling != null ? spec.cooling.result
                    : spec.manual != null ? spec.manual.result : spec.barrel.result;
            if (output == null) continue;
            if (!output.equals("minecraft:bone_meal") && !ForgeRegistries.ITEMS.containsKey(new ResourceLocation(output)))
                throw new IllegalArgumentException("Unknown output " + output + " in " + entry.getKey());
        }
    }

    java.util.Collection<ProcessSpec> displays() {
        return java.util.Collections.unmodifiableCollection(entries.values());
    }

    boolean liveBatch(String input, String output, int size, int steps, String signature) {
        for (ProcessSpec spec : entries.values()) {
            ManualRecipe manual = spec.manual;
            if (manual != null && manual.actions != null && manual.required == size
                    && steps > 0 && steps < manual.actions.length && HeatInventory.signature(manual).equals(signature)
                    && matches(spec, input) && matches(spec, output)) return true;
        }
        return false;
    }

    java.util.List<CoolingRule> treatments(String item) {
        java.util.List<CoolingRule> found = new java.util.ArrayList<>();
        for (ProcessSpec spec : entries.values())
            if (spec.cooling != null && spec.cooling.accepts(item, this::matchesTag)) found.add(spec.cooling);
        return found;
    }

    boolean matches(ProcessSpec spec, String item) {
        if (spec.cooling != null) return spec.cooling.accepts(item, this::matchesTag);
        if (!spec.tag) return spec.ingredient.equals(item);
        return matchesTag(spec.ingredient, item);
    }

    private boolean matchesTag(String tag, String item) {
        switch (tag) {
            case "c:strings":
                if (item.equals("minecraft:string") || item.equals("firstworks:twine")) return true;
                net.minecraft.item.Item candidate = net.minecraft.item.Item.getByNameOrId(item);
                if (candidate == null) return false;
                net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(candidate);
                for (net.minecraft.item.ItemStack string : net.minecraftforge.oredict.OreDictionary.getOres("string"))
                    if (net.minecraftforge.oredict.OreDictionary.itemMatches(string, stack, false)) return true;
                return false;
            case "firstworks:lime_sources/eggs": return item.equals("minecraft:egg");
            case "firstworks:tree_bark": return item.equals("firstworks:tree_bark");
            case "firstworks:raw_hides": return item.equals("firstworks:raw_hide");
            default: return false;
        }
    }

    BarrelRule barrel(String item) {
        for (ProcessSpec spec : entries.values())
            if (spec.barrel != null && matches(spec, item)) return spec.barrel;
        return null;
    }

    boolean catalyst(String station, String item) {
        for (ProcessSpec spec : entries.values()) {
            ManualRecipe candidate = spec.manual;
            if (candidate != null && candidate.station.equals(station) && candidate.catalyst != null
                    && candidate.acceptsCatalyst(item, 64)) return true;
        }
        return false;
    }

    int batchLimit(String item) {
        int limit = 0;
        for (ProcessSpec spec : entries.values())
            if (spec.manual != null && spec.manual.station.equals("stone_anvil") && matches(spec, item))
                limit = Math.max(limit, spec.manual.required);
        return limit;
    }

    int capacity(String item) {
        int longest = 0;
        for (ProcessSpec spec : entries.values()) {
            if (spec.manual != null && spec.manual.heatTicks > longest && matches(spec, item))
                longest = spec.manual.heatTicks;
        }
        if (longest > 0) return longest;
        return item.equals(HeatData.INGOT) || item.equals("firstworks:cast_copper_billet")
                || item.equals("firstworks:annealed_copper_billet") ? 3600 : 0;
    }

    ManualRecipe select(String station, String item, int count) {
        return select(station, item, count, null, 0);
    }

    ManualRecipe select(String station, String item, int count, String extra, int amount) {
        ManualRecipe best = null;
        for (ProcessSpec spec : entries.values()) {
            ManualRecipe recipe = spec.manual;
            if (recipe != null && recipe.station.equals(station) && count >= recipe.required
                    && (extra == null || recipe.acceptsCatalyst(extra, amount))
                    && recipe.preferredTo(best) && matches(spec, item)) best = recipe;
        }
        return best;
    }
}
