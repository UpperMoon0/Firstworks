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
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class ProcessRecipe implements Recipe<Container> {
    private static final Map<String, Supplier<RecipeType<ProcessRecipe>>> TYPES = new HashMap<>();
    private static final Map<String, Supplier<RecipeSerializer<ProcessRecipe>>> SERIALIZERS = new HashMap<>();
    private static final Gson GSON = new Gson();
    final ProcessSpec spec;
    private final ResourceLocation id;

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers =
                DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "firstworks");
        DeferredRegister<RecipeType<?>> types = DeferredRegister.create(Registries.RECIPE_TYPE, "firstworks");
        for (String kind : ProcessSpec.TYPES) {
            TYPES.put(kind, types.register(kind, () -> new RecipeType<ProcessRecipe>() {
                @Override public String toString() { return "firstworks:" + kind; }
            }));
            SERIALIZERS.put(kind, serializers.register(kind, () -> new Serializer(kind)));
        }
        types.register(bus);
        serializers.register(bus);
    }

    private ProcessRecipe(ResourceLocation id, String kind, JsonObject data) {
        this.id = id;
        spec = new ProcessSpec(kind, data);
        spec.bind(json -> new StackPatch(new CoolingPatch(json)), NativeIngredient::new);
        if (spec.cooling != null && spec.cooling.patch != null) spec.cooling.nativePatch = new StackPatch(spec.cooling.patch);
        if (spec.barrel != null) spec.barrel.fluidTag = BarrelFluids::tagged;
        if (spec.manual != null && spec.manual.catalystTag)
            spec.manual.catalystMatches = (key, test) -> spec.extra.matches(key, ProcessRecipe::matchesTag, test);
        spec.identify(id.toString());
        if (spec.cooling != null && spec.cooling.result == null) return;
        if (spec.barrel != null && spec.barrel.outputFluid != null && BarrelFluids.resolve(spec.barrel.outputFluid) == null)
            throw new com.google.gson.JsonParseException("Unknown barrel output fluid");
        if (spec.barrel == null || spec.barrel.hasItem) {
            ItemStack output = result();
            if (output.isEmpty() || output.getCount() > output.getMaxStackSize())
                throw new com.google.gson.JsonParseException("Invalid processing result " + data);
        }
    }

    static ItemStack stack(String item, int count) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(item)), count);
    }

    boolean accepts(String item) {
        return accepts(item, null);
    }

    boolean accepts(String item, ItemStack stack) {
        return spec.input.matches(item, ProcessRecipe::matchesTag,
                stack == null ? null : condition -> StackPatch.matches(stack, condition));
    }

    static boolean matchesTag(String tagId, String item) {
        return stack(item, 1).is(TagKey.create(Registries.ITEM, new ResourceLocation(tagId)));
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
        if (level.getServer() == null) {
            List<ProcessRecipe> client = new ArrayList<>();
            for (Object recipe : level.getRecipeManager().getRecipes())
                if (recipe instanceof ProcessRecipe) client.add((ProcessRecipe) recipe);
            return client;
        }
        return CACHE.computeIfAbsent(level.getServer().getRecipeManager(), manager -> {
            Map<String, ProcessRecipe> sorted = new TreeMap<>();
            for (Recipe<?> recipe : manager.getRecipes())
                if (recipe instanceof ProcessRecipe) sorted.put(recipe.getId().toString(), (ProcessRecipe) recipe);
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
        return select(level, "hand_spindle", ForgeRegistries.ITEMS.getKey(input.getItem()).toString(), input.getCount(), null, 0, input, null);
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
        return stack.is(TagKey.create(Registries.ITEM, new ResourceLocation("firstworks:heatable_items"))) ? 3600 : 0;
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
    @Override public boolean matches(Container input, Level level) {
        if (input.getContainerSize() == 0 || input.getItem(0).isEmpty()) return false;
        return accepts(ForgeRegistries.ITEMS.getKey(input.getItem(0).getItem()).toString(), input.getItem(0))
                && input.getItem(0).getCount() >= (spec.cooling != null ? spec.cooling.count : spec.barrel != null ? spec.barrel.count : spec.manual.required);
    }
    @Override public ResourceLocation getId() { return id; }
    @Override public ItemStack assemble(Container input, RegistryAccess access) { return result(); }
    @Override public ItemStack getResultItem(RegistryAccess access) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }

    private static final class Serializer implements RecipeSerializer<ProcessRecipe> {
        private final String kind;
        Serializer(String kind) { this.kind = kind; }
        @Override public ProcessRecipe fromJson(ResourceLocation id, JsonObject data) {
            return new ProcessRecipe(id, kind, data);
        }
        @Override public ProcessRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return fromJson(id, GSON.fromJson(buffer.readUtf(), JsonObject.class));
        }
        @Override public void toNetwork(FriendlyByteBuf buffer, ProcessRecipe recipe) {
            buffer.writeUtf(recipe.spec.data.toString());
        }
    }
}
