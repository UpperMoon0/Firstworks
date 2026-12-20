package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.*;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.registries.ForgeRegistryEntry;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class ProcessRecipe implements IRecipe<IInventory> {
    private static final Map<String, Supplier<IRecipeType<ProcessRecipe>>> TYPES = new HashMap<>();
    private static final Map<String, Supplier<IRecipeSerializer<ProcessRecipe>>> SERIALIZERS = new HashMap<>();
    private static final Gson GSON = new Gson();
    final ProcessSpec spec;
    private final ResourceLocation id;

    static void register(IEventBus bus) {
        DeferredRegister<IRecipeSerializer<?>> serializers =
                DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "firstworks");
        for (String kind : ProcessSpec.TYPES) {
            IRecipeType<ProcessRecipe> type = IRecipeType.register("firstworks:" + kind);
            TYPES.put(kind, () -> type);
            SERIALIZERS.put(kind, serializers.register(kind, () -> new Serializer(kind)));
        }
        serializers.register(bus);
    }

    private ProcessRecipe(ResourceLocation id, String kind, JsonObject data) {
        this.id = id;
        spec = new ProcessSpec(kind, data);
        if (spec.manual != null && spec.manual.catalystTag)
            spec.manual.catalystMatches = key -> matchesTag(spec.catalyst, key);
        spec.identify(id.toString());
        if (spec.cooling != null && spec.cooling.result == null) return;
        if (spec.barrel == null || !spec.barrel.brewsTannin) {
            ItemStack output = result();
            if (output.isEmpty() || output.getCount() > output.getMaxStackSize())
                throw new com.google.gson.JsonParseException("Invalid processing result " + data);
        }
    }

    static ItemStack stack(String item, int count) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(item)), count);
    }

    boolean accepts(String item) {
        if (spec.cooling != null) return spec.cooling.accepts(item, ProcessRecipe::matchesTag);
        if (!spec.tag) return spec.ingredient.equals(item);
        return matchesTag(spec.ingredient, item);
    }

    private static boolean matchesTag(String tagId, String item) {
        net.minecraft.tags.ITag<net.minecraft.item.Item> tag = ItemTags.getAllTags().getTag(new ResourceLocation(tagId));
        return tag != null && tag.contains(stack(item, 1).getItem());
    }

    private ItemStack result() {
        if (spec.cooling != null) return spec.cooling.result == null ? ItemStack.EMPTY
                : stack(spec.cooling.result, spec.cooling.amount);
        if (spec.barrel != null)
            return spec.barrel.brewsTannin ? ItemStack.EMPTY : stack(spec.barrel.result, spec.barrel.yield);
        return stack(spec.manual.result, spec.manual.yieldCount);
    }

    // Server resources own a new recipe manager after reload. Never retain the old world.
    private static final Map<RecipeManager, List<ProcessRecipe>> CACHE = new WeakHashMap<>();

    static ProcessRecipe named(net.minecraft.world.World level, String id) {
        if (id != null) for (ProcessRecipe recipe : recipes(level))
            if (id.equals(recipe.spec.recipeId())) return recipe;
        return null;
    }

    private static synchronized List<ProcessRecipe> recipes(World level) {
        if (level == null || level.getServer() == null) return Collections.emptyList();
        return CACHE.computeIfAbsent(level.getServer().getRecipeManager(), manager -> {
            Map<String, ProcessRecipe> sorted = new TreeMap<>();
            for (IRecipe<?> recipe : manager.getRecipes())
                if (recipe instanceof ProcessRecipe) sorted.put(recipe.getId().toString(), (ProcessRecipe) recipe);
            return new ArrayList<>(sorted.values());
        });
    }

    static boolean liveBatch(World level, String input, String output, int size, int steps, String signature) {
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe manual = recipe.spec.manual;
            if (manual != null && manual.actions != null && manual.required == size
                    && steps > 0 && steps < manual.actions.length && HeatInventory.signature(manual).equals(signature)
                    && recipe.accepts(input) && recipe.accepts(output)) return true;
        }
        return false;
    }

    static List<CoolingRule> treatments(World level, String item) {
        List<CoolingRule> found = new ArrayList<>();
        for (ProcessRecipe recipe : recipes(level)) {
            if (recipe.spec.cooling != null && recipe.accepts(item)) found.add(recipe.spec.cooling);
        }
        return found;
    }

    static boolean catalyst(World level, String station, String item) {
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.station.equals(station) && candidate.catalyst != null
                    && candidate.acceptsCatalyst(item, 64)) return true;
        }
        return false;
    }

    static ManualRecipe spin(World level, ItemStack input) {
        if (input.isEmpty()) return null;
        return select(level, "hand_spindle", ForgeRegistries.ITEMS.getKey(input.getItem()).toString(), input.getCount());
    }

    static BarrelRule find(World level, String item) {
        for (ProcessRecipe recipe : recipes(level))
            if (recipe.spec.barrel != null && recipe.accepts(item)) return recipe.spec.barrel;
        return null;
    }

    static int batchLimit(World level, String item) {
        int limit = 0;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.station.equals("stone_anvil") && recipe.accepts(item))
                limit = Math.max(limit, candidate.required);
        }
        return limit;
    }

    static int capacity(World level, String item) {
        int longest = 0;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.heatTicks > longest && recipe.accepts(item))
                longest = candidate.heatTicks;
        }
        if (longest > 0) return longest;
        net.minecraft.tags.ITag<net.minecraft.item.Item> tag = ItemTags.getAllTags().getTag(new ResourceLocation("firstworks:heatable_items"));
        return tag != null && tag.contains(stack(item, 1).getItem()) ? 3600 : 0;
    }

    static ManualRecipe select(World level, String station, String item, int available) {
        return select(level, station, item, available, null, 0);
    }

    static ManualRecipe select(World level, String station, String item, int available, String extra, int amount) {
        ManualRecipe best = null;
        for (ProcessRecipe recipe : recipes(level)) {
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate != null && candidate.station.equals(station) && candidate.required <= available
                    && (extra == null || candidate.acceptsCatalyst(extra, amount))
                    && candidate.preferredTo(best) && recipe.accepts(item)) best = candidate;
        }
        return best;
    }

    @Override public IRecipeSerializer<ProcessRecipe> getSerializer() { return SERIALIZERS.get(spec.kind).get(); }
    @Override public IRecipeType<ProcessRecipe> getType() { return TYPES.get(spec.kind).get(); }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean matches(IInventory input, World level) {
        if (input.getContainerSize() == 0 || input.getItem(0).isEmpty()) return false;
        return accepts(ForgeRegistries.ITEMS.getKey(input.getItem(0).getItem()).toString())
                && input.getItem(0).getCount() >= (spec.cooling != null ? spec.cooling.count : spec.barrel != null ? spec.barrel.count : spec.manual.required);
    }
    @Override public ResourceLocation getId() { return id; }
    @Override public ItemStack assemble(IInventory input) { return result(); }
    @Override public ItemStack getResultItem() { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }

    private static final class Serializer extends ForgeRegistryEntry<IRecipeSerializer<?>> implements IRecipeSerializer<ProcessRecipe> {
        private final String kind;
        Serializer(String kind) { this.kind = kind; }
        @Override public ProcessRecipe fromJson(ResourceLocation id, JsonObject data) {
            return new ProcessRecipe(id, kind, data);
        }
        @Override public ProcessRecipe fromNetwork(ResourceLocation id, PacketBuffer buffer) {
            return fromJson(id, GSON.fromJson(buffer.readUtf(), JsonObject.class));
        }
        @Override public void toNetwork(PacketBuffer buffer, ProcessRecipe recipe) {
            buffer.writeUtf(recipe.spec.data.toString());
        }
    }
}
