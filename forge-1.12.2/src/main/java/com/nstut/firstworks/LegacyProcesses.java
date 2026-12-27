package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/** Minecraft 1.12 has no server datapacks. Load indexed defaults plus server config at startup. */
final class LegacyProcesses {
    private static final Gson GSON = new Gson();
    static LegacyProcesses active = new LegacyProcesses(null);
    private final Map<String, String[]> fluidTags = new HashMap<>();

    boolean tagged(String tag, String fluid) {
        return BarrelFluids.tagged(tag, fluid) || Arrays.asList(fluidTags.getOrDefault(tag, new String[0])).contains(fluid);
    }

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
            if (folder == null) return;
            File tags = new File(folder.getParentFile(), "fluid_tags.json");
            if (tags.isFile()) {
                try (Reader input = Files.newBufferedReader(tags.toPath(), StandardCharsets.UTF_8)) {
                    GSON.fromJson(input, JsonObject.class).entrySet().forEach(entry -> {
                        String[] ids = GSON.fromJson(entry.getValue(), String[].class);
                        for (String id : ids)
                            if (id == null || !id.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+"))
                                throw new IllegalArgumentException("Invalid fluid in " + entry.getKey());
                        fluidTags.put(entry.getKey(), ids);
                    });
                }
            }
            if (!folder.exists()) return;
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
        CopperSupply.active.resolve(data);
        ProcessSpec spec = new ProcessSpec(type.substring("firstworks:".length()), data);
        if (PortSettings.active.disabledRecipe(name)) return;
        spec.bind(json -> new StackPatch(new CoolingPatch(json)), NativeIngredient::new);
        if (spec.cooling != null && spec.cooling.patch != null) spec.cooling.nativePatch = new StackPatch(spec.cooling.patch);
        if (spec.barrel != null) spec.barrel.fluidTag = this::tagged;
        if (spec.manual != null && spec.manual.catalystTag)
            spec.manual.catalystMatches = (key, test) -> spec.extra.matches(key, this::matchesTag, test);
        spec.identify("firstworks:" + name);
        entries.put(name, spec);
    }

    void validateOutputs() {
        for (Map.Entry<String, ProcessSpec> entry : entries.entrySet()) {
            ProcessSpec spec = entry.getValue();
            if (spec.barrel != null && spec.barrel.outputFluid != null && BarrelFluids.resolve(spec.barrel.outputFluid) == null)
                throw new IllegalArgumentException("Unknown fluid output in " + entry.getKey());
            if (spec.barrel != null && !spec.barrel.hasItem) continue;
            String output = spec.cooling != null ? spec.cooling.result
                    : spec.manual != null ? spec.manual.result : spec.barrel.result;
            if (output == null) continue;
            if (!output.equals("minecraft:bone_meal") && !ForgeRegistries.ITEMS.containsKey(new ResourceLocation(output)))
                throw new IllegalArgumentException("Unknown output " + output + " in " + entry.getKey());
            if (spec.cooling == null && !output.equals("minecraft:bone_meal")) {
                net.minecraft.item.ItemStack stack = WorkshopItems.INSTANCE.create(output);
                stack.setCount(spec.manual == null ? spec.barrel.yield : spec.manual.yieldCount);
                stack = StackPatch.apply(stack, spec.manual == null ? spec.barrel.components : spec.manual.components);
                if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize())
                    throw new IllegalArgumentException("Invalid output in " + entry.getKey());
            }
        }
    }

    java.util.Collection<ProcessSpec> displays() {
        return java.util.Collections.unmodifiableCollection(entries.values());
    }

    boolean liveBatch(ItemStack input, ItemStack output, int size, int steps, String signature) {
        for (ProcessSpec spec : entries.values()) {
            ManualRecipe manual = spec.manual;
            if (manual != null && manual.actions != null && manual.required == size
                    && steps > 0 && steps < manual.actions.length && HeatInventory.signature(manual).equals(signature)
                    && matches(spec, WorkshopItems.INSTANCE.id(input), input)
                    && matches(spec, WorkshopItems.INSTANCE.id(output), output)) return true;
        }
        return false;
    }

    java.util.List<CoolingRule> treatments(String item, ItemStack stack) {
        java.util.List<CoolingRule> found = new java.util.ArrayList<>();
        for (ProcessSpec spec : entries.values())
            if (spec.cooling != null && matches(spec, item, stack)) found.add(spec.cooling);
        return found;
    }

    boolean matches(ProcessSpec spec, String item) {
        return matches(spec, item, null);
    }

    boolean matches(ProcessSpec spec, String item, ItemStack stack) {
        return spec.input.matches(item, this::matchesTag,
                stack == null ? null : condition -> StackPatch.matches(stack, condition));
    }

    boolean matchesTag(String tag, String item) {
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
        return barrel(item, null, rule -> true);
    }

    BarrelRule barrel(String item, ItemStack stack, java.util.function.Predicate<BarrelRule> test) {
        for (ProcessSpec spec : entries.values())
            if (spec.barrel != null && matches(spec, item, stack) && test.test(spec.barrel)) return spec.barrel;
        return null;
    }

    boolean prefersCatalyst(String station, ItemStack input, ItemStack held, int extra) {
        return ProcessSpec.prefersCatalyst(entries.values(),
                station, WorkshopItems.INSTANCE.id(held), input.getCount(), extra, this::matchesTag, condition -> StackPatch.matches(held, condition));
    }

    boolean catalyst(String station, String item) {
        return catalyst(station, item, null);
    }

    boolean catalyst(String station, String item, ItemStack stack) {
        for (ProcessSpec spec : entries.values()) {
            if (spec.extra != null && spec.manual.station.equals(station)
                    && spec.extra.matches(item, this::matchesTag,
                    stack == null ? null : condition -> StackPatch.matches(stack, condition))) return true;
        }
        return false;
    }

    int batchLimit(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String item = WorkshopItems.INSTANCE.id(stack);
        int limit = 0;
        for (ProcessSpec spec : entries.values())
            if (spec.manual != null && spec.manual.station.equals("stone_anvil") && matches(spec, item, stack))
                limit = Math.max(limit, spec.manual.required);
        return limit;
    }

    ManualRecipe previewForge(ItemStack stack) {
        if (stack.isEmpty()) return null;
        String item = WorkshopItems.INSTANCE.id(stack);
        String signature = HotItems.forgeSignature(stack);
        ManualRecipe best = null;
        for (ProcessSpec spec : entries.values()) {
            ManualRecipe candidate = spec.manual;
            if (candidate != null && candidate.previewOver(best, stack.getCount(), signature)
                    && matches(spec, item, stack)) best = candidate;
        }
        return best;
    }

    int capacity(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String item = WorkshopItems.INSTANCE.id(stack);
        int longest = 0;
        for (ProcessSpec spec : entries.values()) {
            if (spec.manual != null && spec.manual.station.equals("stone_anvil") && spec.manual.heatTicks > longest && matches(spec, item, stack))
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
        return select(station, item, count, extra, amount, null, null);
    }

    ManualRecipe select(String station, String item, int count, String extra, int amount,
                               ItemStack input, ItemStack catalyst) {
        return select(station, item, count, extra, amount, input, catalyst, false);
    }

    ManualRecipe select(String station, String item, int count, String extra, int amount,
                               ItemStack input, ItemStack catalyst, boolean smallest) {
        return select(station, item, count, extra, amount, input, catalyst, smallest, null);
    }

    ManualRecipe select(String station, String item, int count, String extra, int amount,
                               ItemStack input, ItemStack catalyst, boolean smallest, String action) {
        String signature = input != null && "stone_anvil".equals(station) ? HotItems.forgeSignature(input) : "";
        ManualRecipe best = null;
        for (ProcessSpec spec : entries.values()) {
            ManualRecipe recipe = spec.manual;
            if (spec.eligible(station, count, extra, amount, this::matchesTag,
                    catalyst == null ? null : condition -> StackPatch.matches(catalyst, condition))
                    && recipe.matchesWorkpiece(signature)
                    && (smallest ? recipe.smallerThan(best) : recipe.preferredForStrike(best, input == null ? count : input.getCount(), action)) && matches(spec, item, input)) best = recipe;
        }
        return best;
    }
}
