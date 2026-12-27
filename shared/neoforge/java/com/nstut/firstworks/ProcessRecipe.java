package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import com.mojang.serialization.*;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ProcessRecipe implements Recipe<RecipeInput> {
    private static final Map<String, Supplier<RecipeType<ProcessRecipe>>> TYPES = new HashMap<>();
    private static final Map<String, Supplier<RecipeSerializer<ProcessRecipe>>> SERIALIZERS = new HashMap<>();
    private static final Gson GSON = new Gson();
    final ProcessSpec spec;

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers =
                DeferredRegister.create(Registries.RECIPE_SERIALIZER, "firstworks");
        DeferredRegister<RecipeType<?>> types = DeferredRegister.create(Registries.RECIPE_TYPE, "firstworks");
        for (String kind : ProcessSpec.TYPES) {
            TYPES.put(kind, types.register(kind, () -> new RecipeType<ProcessRecipe>() {
                @Override public String toString() { return "firstworks:" + kind; }
            }));
            SERIALIZERS.put(kind, serializers.register(kind, () -> new RecipeSerializer<>(codec(kind),
                    net.minecraft.network.codec.StreamCodec.of(
                            (buffer, recipe) -> ByteBufCodecs.STRING_UTF8.encode(buffer, recipe.spec.data.toString()),
                            buffer -> new ProcessRecipe(kind, GSON.fromJson(ByteBufCodecs.STRING_UTF8.decode(buffer), JsonObject.class),
                                    buffer.registryAccess().createSerializationContext(JsonOps.INSTANCE))))));
        }
        types.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ProcessRecipe::sync);
        serializers.register(bus);
    }

    private static void sync(net.neoforged.neoforge.event.OnDatapackSyncEvent event) {
        for (Supplier<RecipeType<ProcessRecipe>> type : TYPES.values()) event.sendRecipes(type.get());
    }

    private ProcessRecipe(String kind, JsonObject data, DynamicOps<com.google.gson.JsonElement> ops) {
        spec = new ProcessSpec(kind, data, true);
        spec.bind(json -> new StackPatch(json, ops), json -> new NativeIngredient(json, ops));
        if (spec.barrel != null) spec.barrel.fluidTag = BarrelFluids::tagged;
        if (spec.manual != null && spec.manual.catalystTag)
            spec.manual.catalystMatches = (key, test) -> spec.extra.matches(key, ProcessRecipe::matchesTag, test);
    }

    // Item components are bound after the asynchronous recipe decoding phase.
    private boolean usable() {
        if (spec.cooling != null) return spec.cooling.result == null || !result().isEmpty();
        if (spec.barrel != null && spec.barrel.outputFluid != null && BarrelFluids.resolve(spec.barrel.outputFluid) == null)
            return false;
        if (spec.barrel != null && !spec.barrel.hasItem) return true;
        ItemStack output = result();
        return !output.isEmpty() && output.getCount() <= output.getMaxStackSize();
    }

    static ItemStack stack(String item, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(item)), count);
    }

    boolean accepts(String item) {
        return accepts(item, null);
    }

    boolean accepts(String item, ItemStack stack) {
        return spec.input.matches(item, ProcessRecipe::matchesTag,
                stack == null ? null : condition -> StackPatch.matches(stack, condition));
    }

    static boolean matchesTag(String tagId, String item) {
        return stack(item, 1).is(TagKey.create(Registries.ITEM, Identifier.parse(tagId)));
    }

    static ItemStack result(ManualRecipe recipe) {
        return StackPatch.apply(stack(recipe.result, recipe.yieldCount), recipe.components);
    }

    private ItemStack result() {
        if (spec.cooling != null) return spec.cooling.result == null ? ItemStack.EMPTY
                : stack(spec.cooling.result, spec.cooling.amount);
        if (spec.barrel != null)
            return !spec.barrel.hasItem ? ItemStack.EMPTY
                    : StackPatch.apply(stack(spec.barrel.result, spec.barrel.yield), spec.barrel.components);
        return result(spec.manual);
    }

    // Server resources own a new recipe manager after reload. Never retain the old world.
    private static final Map<RecipeManager, List<ProcessRecipe>> CACHE = new WeakHashMap<>();

    static ProcessRecipe named(net.minecraft.world.level.Level level, String id) {
        if (id != null) for (ProcessRecipe recipe : recipes(level))
            if (id.equals(recipe.spec.recipeId())) return recipe;
        return null;
    }

    private static synchronized List<ProcessRecipe> recipes(Level level) {
        if (level == null) return Collections.emptyList();
        if (level.getServer() == null) return ClientProcesses.recipes;
        return CACHE.computeIfAbsent(level.getServer().getRecipeManager(), manager -> {
            Map<String, ProcessRecipe> sorted = new TreeMap<>();
            for (RecipeHolder<?> holder : manager.getRecipes())
                if (holder.value() instanceof ProcessRecipe recipe && recipe.usable()) {
                    String id = holder.id().identifier().toString();
                    recipe.spec.identify(id);
                    sorted.put(id, recipe);
                }
            return new ArrayList<>(sorted.values());
        });
    }

    static boolean liveBatch(Level level, ItemStack input, ItemStack output, int size, int steps, String signature) {
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe manual = recipe.spec.manual;
            if (manual != null && manual.actions != null && manual.required == size
                    && steps > 0 && steps < manual.actions.length && HeatInventory.signature(manual).equals(signature)
                    && recipe.accepts(WorkshopItems.INSTANCE.id(input), input)
                    && recipe.accepts(WorkshopItems.INSTANCE.id(output), output)) return true;
        }
        return false;
    }

    static List<CoolingRule> treatments(Level level, String item, ItemStack stack) {
        List<CoolingRule> found = new ArrayList<>();
        for (ProcessRecipe recipe : recipes(level)) {
            if (recipe.spec.cooling != null && recipe.accepts(item, stack)) found.add(recipe.spec.cooling);
        }
        return found;
    }

    static boolean prefersCatalyst(Level level, String station, ItemStack input, ItemStack held, int extra) {
        return ProcessSpec.prefersCatalyst(() -> recipes(level).stream().map(recipe -> recipe.spec).iterator(),
                station, WorkshopItems.INSTANCE.id(held), input.getCount(), extra, ProcessRecipe::matchesTag, condition -> StackPatch.matches(held, condition));
    }

    static boolean catalyst(Level level, String station, String item) {
        return catalyst(level, station, item, null);
    }

    static boolean catalyst(Level level, String station, String item, ItemStack stack) {
        for (ProcessRecipe recipe : recipes(level)) {
            if (recipe.spec.extra != null && recipe.spec.manual.station.equals(station)
                    && recipe.spec.extra.matches(item, ProcessRecipe::matchesTag,
                    stack == null ? null : condition -> StackPatch.matches(stack, condition))) return true;
        }
        return false;
    }

    static ManualRecipe spin(Level level, ItemStack input) {
        if (input.isEmpty()) return null;
        return select(level, "hand_spindle", BuiltInRegistries.ITEM.getKey(input.getItem()).toString(), input.getCount(), null, 0, input, null);
    }

    static BarrelRule find(Level level, String item) {
        return find(level, item, null, rule -> true);
    }

    static BarrelRule find(Level level, String item, ItemStack stack, java.util.function.Predicate<BarrelRule> test) {
        for (ProcessRecipe recipe : recipes(level))
            if (recipe.spec.barrel != null && recipe.accepts(item, stack) && test.test(recipe.spec.barrel)) return recipe.spec.barrel;
        return null;
    }

    static int batchLimit(Level level, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String item = WorkshopItems.INSTANCE.id(stack);
        int limit = 0;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.station.equals("stone_anvil") && recipe.accepts(item, stack))
                limit = Math.max(limit, candidate.required);
        }
        return limit;
    }

    static ManualRecipe previewForge(Level level, ItemStack stack) {
        if (stack.isEmpty()) return null;
        String item = WorkshopItems.INSTANCE.id(stack);
        String signature = HotItems.forgeSignature(stack);
        ManualRecipe best = null;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.previewOver(best, stack.getCount(), signature)
                    && recipe.accepts(item, stack)) best = candidate;
        }
        return best;
    }

    static int capacity(Level level, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String item = WorkshopItems.INSTANCE.id(stack);
        int longest = 0;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.station.equals("stone_anvil") && candidate.heatTicks > longest && recipe.accepts(item, stack))
                longest = candidate.heatTicks;
        }
        if (longest > 0) return longest;
        return stack.is(TagKey.create(Registries.ITEM, Identifier.parse("firstworks:heatable_items"))) ? 3600 : 0;
    }

    static ManualRecipe select(Level level, String station, String item, int available) {
        return select(level, station, item, available, null, 0);
    }

    static ManualRecipe select(Level level, String station, String item, int available, String extra, int amount) {
        return select(level, station, item, available, extra, amount, null, null);
    }

    static ManualRecipe select(Level level, String station, String item, int available, String extra, int amount,
                               ItemStack input, ItemStack catalyst) {
        return select(level, station, item, available, extra, amount, input, catalyst, false);
    }

    static ManualRecipe select(Level level, String station, String item, int available, String extra, int amount,
                               ItemStack input, ItemStack catalyst, boolean smallest) {
        return select(level, station, item, available, extra, amount, input, catalyst, smallest, null);
    }

    static ManualRecipe select(Level level, String station, String item, int available, String extra, int amount,
                               ItemStack input, ItemStack catalyst, boolean smallest, String action) {
        String signature = input != null && "stone_anvil".equals(station) ? HotItems.forgeSignature(input) : "";
        ManualRecipe best = null;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (recipe.eligible(station, available, extra, amount, catalyst)
                    && candidate.matchesWorkpiece(signature)
                    && (smallest ? candidate.smallerThan(best) : candidate.preferredForStrike(best, input == null ? available : input.getCount(), action)) && recipe.accepts(item, input)) best = candidate;
        }
        return best;
    }

    private boolean eligible(String station, int available, String extra, int amount, ItemStack catalyst) {
        return spec.eligible(station, available, extra, amount, ProcessRecipe::matchesTag,
                catalyst == null ? null : condition -> StackPatch.matches(catalyst, condition));
    }

    static int anvilChoices(Level level, HeatInventory<ItemStack> slots) {
        ItemStack stack = slots.input;
        if (stack.isEmpty()) return 0;
        String extra = slots.mold.isEmpty() ? "" : slots.id(slots.mold);
        boolean started = slots.worked(stack) > 0;
        int count = 0;
        for (ProcessRecipe recipe : recipes(level)) {
            if (recipe.eligible("stone_anvil", stack.getCount(), extra, slots.mold.getCount(), slots.mold)
                    && recipe.accepts(slots.id(stack), stack)
                    && (!started || slots.matchesProgress(stack, recipe.spec.manual))) count++;
        }
        return count;
    }

    @Override public RecipeSerializer<ProcessRecipe> getSerializer() { return SERIALIZERS.get(spec.kind).get(); }
    @Override public RecipeType<ProcessRecipe> getType() { return TYPES.get(spec.kind).get(); }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean matches(RecipeInput input, Level level) {
        if (input.size() == 0 || input.getItem(0).isEmpty()) return false;
        return accepts(BuiltInRegistries.ITEM.getKey(input.getItem(0).getItem()).toString(), input.getItem(0))
                && input.getItem(0).getCount() >= (spec.cooling != null ? spec.cooling.count : spec.barrel != null ? spec.barrel.count : spec.manual.required);
    }
    @Override public ItemStack assemble(RecipeInput input) { return result(); }
    @Override public boolean showNotification() { return false; }
    @Override public String group() { return ""; }
    @Override public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    @Override public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }

    private static MapCodec<ProcessRecipe> codec(String kind) {
        return new MapCodec<>() {
            @Override public <T> DataResult<ProcessRecipe> decode(DynamicOps<T> ops, MapLike<T> input) {
                try {
                    JsonObject data = ops.convertTo(JsonOps.INSTANCE, ops.createMap(input.entries())).getAsJsonObject();
                    data.remove("type");
                    return DataResult.success(new ProcessRecipe(kind, data,
                            ops instanceof net.minecraft.resources.RegistryOps<?> registries
                                    ? registries.withParent(JsonOps.INSTANCE) : JsonOps.INSTANCE));
                } catch (RuntimeException ex) {
                    return DataResult.error(() -> "Invalid " + kind + " recipe " + ex);
                }
            }

            @Override public <T> RecordBuilder<T> encode(ProcessRecipe recipe, DynamicOps<T> ops, RecordBuilder<T> out) {
                recipe.spec.data.entrySet().forEach(e -> out.add(e.getKey(), JsonOps.INSTANCE.convertTo(ops, e.getValue())));
                return out;
            }

            @Override public <T> Stream<T> keys(DynamicOps<T> ops) {
                return Stream.of("ingredient", "input_count", "result", "station", "work", "duration", "presses",
                        "catalyst", "catalyst_count", "consume_catalyst", "required_temperature", "forge", "strokes", "weaving",
                        "medium", "minimum_entry_temperature", "completion_temperature", "marker", "excluded_marker",
                        "block_reheating", "preserve_forge_progress", "priority", "result_heat", "processing", "fluid", "fluid_amount", "output_fluid", "output_fluid_amount", "sealed")
                        .map(ops::createString);
            }
        };
    }
}
