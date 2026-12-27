package com.nstut.firstworks.content.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.nstut.firstworks.registry.ModDataComponents;
import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModRecipes;
import com.nstut.firstworks.registry.ModTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalInt;

/** Heat expires against world time, including in inventories and unloaded containers. */
public record ItemHeat(int ticks, int capacity, long updatedAt, double temperatureCelsius, double maximumCelsius, double multiplier, double endpoint, String dimension, String medium) {
    public ItemHeat(int ticks, int capacity, long updatedAt) { this(ticks, capacity, updatedAt, -1, -1); }
    public ItemHeat(int ticks, int capacity, long updatedAt, double temperature, double maximum, double multiplier, double endpoint, String dimension) {
        this(ticks,capacity,updatedAt,temperature,maximum,multiplier,endpoint,dimension,"");
    }
    public ItemHeat(int ticks, int capacity, long updatedAt, double temperature, double maximum) {
        this(ticks, capacity, updatedAt, temperature, maximum, 1, ThermalModel.AMBIENT, "");
    }
    public static final Codec<ItemHeat> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, 72000).fieldOf("ticks").forGetter(ItemHeat::ticks),
            Codec.intRange(1, 72000).fieldOf("capacity").forGetter(ItemHeat::capacity),
            Codec.LONG.fieldOf("updated_at").forGetter(ItemHeat::updatedAt),
            Codec.doubleRange(-1, 5000).optionalFieldOf("temperature_celsius", -1.0).forGetter(ItemHeat::temperatureCelsius),
            Codec.doubleRange(-1, 5000).optionalFieldOf("maximum_celsius", -1.0).forGetter(ItemHeat::maximumCelsius),
            Codec.doubleRange(0.01, 100).optionalFieldOf("cooling_multiplier", 1.0).forGetter(ItemHeat::multiplier),
            Codec.doubleRange(20, 5000).optionalFieldOf("cooling_endpoint", 20.0).forGetter(ItemHeat::endpoint),
            Codec.STRING.optionalFieldOf("dimension", "").forGetter(ItemHeat::dimension),
            Codec.STRING.optionalFieldOf("medium", "").forGetter(ItemHeat::medium)
    ).apply(i, ItemHeat::new));

    public int remaining(long now) {
        return (int) Math.max(0, Math.ceil(Math.min(ticks, capacity) / multiplier - Math.max(0, now - updatedAt)));
    }
    public static int remaining(ItemStack stack, Level level) {
        ItemHeat heat = stack.get(ModDataComponents.HEAT.get());
        return heat == null || level == null ? 0 : (int) Math.min(72000, Math.ceil(
                Math.max(0, celsius(stack, level) - heat.endpoint) / coolingRate(stack)));
    }
    public static float fraction(ItemStack stack, Level level) {
        ItemHeat heat = stack.get(ModDataComponents.HEAT.get());
        if (heat == null) return 0;
        double maximum = heat.maximumCelsius > ThermalModel.AMBIENT ? heat.maximumCelsius : HeatTemperature.maximum(stack);
        return (float) Math.max(0, Math.min(1, (celsius(stack, level) - ThermalModel.AMBIENT) / (maximum - ThermalModel.AMBIENT)));
    }
    public static boolean workable(ItemStack stack, Level level) { return celsius(stack, level) >= minimumWorkable(stack, level); }
    public static double celsius(ItemStack stack, Level level) {
        return level == null ? ThermalModel.AMBIENT : celsiusAt(stack, level, level.getGameTime());
    }
    static double celsiusAt(ItemStack stack, Level level, long now) {
        ItemHeat heat = stack.get(ModDataComponents.HEAT.get());
        if (heat == null) return ThermalModel.AMBIENT;
        double maximum = heat.maximumCelsius > ThermalModel.AMBIENT ? heat.maximumCelsius : HeatTemperature.maximum(stack);
        double initial = heat.temperatureCelsius >= ThermalModel.AMBIENT ? heat.temperatureCelsius
                : HeatTemperature.celsius((float) heat.ticks / heat.capacity, (int) maximum);
        long elapsed = heat.dimension.isEmpty() || heat.dimension.equals(level.dimension().location().toString())
                ? Math.max(0, now - heat.updatedAt) : 0;
        return Math.max(heat.endpoint, initial - elapsed * coolingRate(stack));
    }
    public static double coolingRate(ItemStack stack) {
        ItemHeat heat = stack.get(ModDataComponents.HEAT.get());
        return heat == null ? 0 : ((heat.maximumCelsius > ThermalModel.AMBIENT ? heat.maximumCelsius : HeatTemperature.maximum(stack))
                - ThermalModel.AMBIENT) / heat.capacity * heat.multiplier;
    }
    public static OptionalInt workableSeconds(ItemStack stack, Level level, double minimum) {
        var heat = stack.get(ModDataComponents.HEAT.get());
        if (heat == null || heat.endpoint >= minimum) return OptionalInt.empty();
        return OptionalInt.of(ThermalModel.workableSeconds(celsius(stack, level), minimum, coolingRate(stack)));
    }

    /** A stack with no hot forging recipe cannot reach a workable temperature. */
    public static double minimumWorkable(ItemStack stack, Level level) {
        return previewForge(stack, level).map(f -> (double) f.minimumTemperature()).orElse(Double.POSITIVE_INFINITY);
    }

    static Optional<ForgeData> previewForge(ItemStack stack, Level level) {
        if (level == null || stack.isEmpty()) return Optional.empty();
        ForgeProgress progress = stack.get(ModDataComponents.FORGE_PROGRESS.get());
        return level.getRecipeManager().getAllRecipesFor(ModRecipes.WORKSHOP_PROCESSING_TYPE.get()).stream()
                .filter(h -> WorkshopRecipe.STONE_ANVIL.equals(h.value().station()) && h.value().ingredient().test(stack)
                        && (progress == null || h.id().toString().equals(progress.recipe())))
                .filter(h -> h.value().forge().filter(f -> f.heatTicks() > 0).isPresent())
                // Prefer the recipe the anvil would select with this stack and no catalyst.
                // A loose ingredient can still show its prospective batch threshold.
                .min(Comparator.comparing((RecipeHolder<WorkshopRecipe> h) ->
                        h.value().inputCount() > stack.getCount() || h.value().hasCatalyst())
                        .thenComparing(WorkshopRecipe.SELECTION_ORDER))
                .flatMap(h -> h.value().forge());
    }

    public static String state(ItemStack stack, Level level) {
        return state(stack, celsius(stack, level), previewForge(stack, level));
    }

    public static String state(ItemStack stack, double temperature, Optional<ForgeData> forge) {
        if (forge.isPresent() && forge.get().heatTicks() > 0) {
            if (temperature >= forge.get().minimumTemperature()) return "workable";
            return temperature > ThermalModel.AMBIENT ? "warm" : "cold";
        }
        if (temperature <= ThermalModel.AMBIENT) return "cold";
        return stack.is(ModItems.CAST_COPPER_BILLET.get()) ? "annealing" : "hot";
    }
    public static int light(ItemStack stack, Level level) { return Math.round(12 * fraction(stack, level)); }
    public static String state(float fraction) {
        return fraction >= 0.25F ? "workable" : fraction > 0 ? "warm" : "cold";
    }
    public static int capacity(ItemStack stack, Level level) {
        if (stack.isEmpty() || level == null) return 0;
        int recipeHeat = level.getRecipeManager().getAllRecipesFor(ModRecipes.WORKSHOP_PROCESSING_TYPE.get()).stream()
                .map(h -> h.value()).filter(r -> WorkshopRecipe.STONE_ANVIL.equals(r.station()) && r.ingredient().test(stack))
                .flatMap(r -> r.forge().stream()).mapToInt(ForgeData::heatTicks).max().orElse(0);
        return recipeHeat > 0 ? recipeHeat : stack.is(ModTags.HEATABLE_ITEMS) ? 3600 : 0;
    }
    public static void set(ItemStack stack, Level level, int ticks, int capacity) {
        setTemperature(stack, level, HeatTemperature.celsius((float) Math.min(ticks, capacity) / capacity,
                HeatTemperature.maximum(stack)), capacity);
    }
    public static void setTemperature(ItemStack stack, Level level, double temperature, int capacity) {
        if (stack.isEmpty() || level == null || capacity <= 0 || !Double.isFinite(temperature)
                || CoolingTreatmentState.blocksReheating(stack)) return;
        stack.remove(ModDataComponents.COOLING_TREATMENT.get());
        writeTemperature(stack, level, temperature, capacity);
    }

    // Assembly can only lower the batch temperature. Preserve treatment state and
    // permanent restrictions without going through the deliberate reheating path.
    static void combine(ItemStack combined, ItemStack incoming, Level level) {
        ItemHeat first = combined.get(ModDataComponents.HEAT.get());
        ItemHeat second = incoming.get(ModDataComponents.HEAT.get());
        double lower = Math.min(celsius(combined, level), celsius(incoming, level));
        if (first == null || second == null || lower <= ThermalModel.AMBIENT) {
            // A pending treatment needs HEAT for the next server observation. Anchor
            // it at ambient first so keeping that component cannot keep the hotter input.
            var treatment = combined.get(ModDataComponents.COOLING_TREATMENT.get());
            if (treatment != null && treatment.due(ThermalModel.AMBIENT)) {
                int capacity = Math.min(first == null ? 1 : first.capacity, second == null ? 1 : second.capacity);
                writeTemperature(combined, level, ThermalModel.AMBIENT, capacity);
            } else {
                clearColdState(combined);
            }
            return;
        }
        writeTemperature(combined, level, lower, Math.min(first.capacity, second.capacity));
    }

    private static void writeTemperature(ItemStack stack, Level level, double temperature, int capacity) {
        int maximum = HeatTemperature.maximum(stack);
        double actual = Math.max(ThermalModel.AMBIENT, Math.min(maximum, temperature));
        int remaining = (int) Math.ceil((actual - ThermalModel.AMBIENT) / (maximum - ThermalModel.AMBIENT) * capacity);
        stack.set(ModDataComponents.HEAT.get(), new ItemHeat(remaining, capacity, level.getGameTime(), actual, maximum, 1, ThermalModel.AMBIENT, level.dimension().location().toString()));
    }
    public static void checkpoint(ItemStack stack, Level level) {
        var heat = stack.get(ModDataComponents.HEAT.get());
        if (heat == null) return;
        double temperature = celsius(stack,level);
        double maximum = heat.maximumCelsius > 20 ? heat.maximumCelsius : HeatTemperature.maximum(stack);
        int ticks = (int)Math.ceil((temperature-20)/(maximum-20)*heat.capacity);
        stack.set(ModDataComponents.HEAT.get(),new ItemHeat(ticks,heat.capacity,level.getGameTime(),temperature,maximum,heat.multiplier,heat.endpoint,level.dimension().location().toString(),heat.medium));
    }
    /** Resolve the old profile before adopting a new medium; identical observations never accelerate cooling. */
    public static void profile(ItemStack stack, Level level, double multiplier, double endpoint) { profile(stack,level,multiplier,endpoint,""); }
    public static void profile(ItemStack stack, Level level, double multiplier, double endpoint, String medium) {
        ItemHeat old = stack.get(ModDataComponents.HEAT.get());
        if (old == null) return;
        double temperature = celsius(stack, level);
        endpoint = Math.min(temperature, Math.max(ThermalModel.AMBIENT, endpoint));
        multiplier = Math.max(0.01, Math.min(100, multiplier));
        String dimension = level.dimension().location().toString();
        if (old.multiplier == multiplier && old.endpoint == endpoint && old.dimension.equals(dimension) && old.medium.equals(medium)) return;
        double maximum = old.maximumCelsius > ThermalModel.AMBIENT ? old.maximumCelsius : HeatTemperature.maximum(stack);
        int ticks = (int) Math.ceil((temperature - ThermalModel.AMBIENT) / (maximum - ThermalModel.AMBIENT) * old.capacity);
        stack.set(ModDataComponents.HEAT.get(), new ItemHeat(ticks, old.capacity, level.getGameTime(), temperature,
                maximum, multiplier, endpoint, dimension, medium));
    }
    private static java.util.function.Supplier<Level> clientLevel = () -> null;

    /** Client setup supplies its thread-safe level lookup without loading client classes on servers. */
    public static void setClientLevelSupplier(java.util.function.Supplier<Level> supplier) { clientLevel = supplier; }

    public static void clearExpired(ItemStack stack, Level level) {
        if (level != null && !stack.isEmpty() && (stack.has(ModDataComponents.HEAT.get())
                || stack.has(ModDataComponents.COOLING_TREATMENT.get()))
                && celsius(stack, level) <= ThermalModel.AMBIENT) clearColdState(stack);
    }

    private static void clearColdState(ItemStack stack) {
        // A pending treatment still needs server observation. Other selections are transient.
        var state = stack.get(ModDataComponents.COOLING_TREATMENT.get());
        if (state != null && !state.recipe().isEmpty() && !state.finished()) return;
        stack.remove(ModDataComponents.HEAT.get());
        stack.remove(ModDataComponents.COOLING_TREATMENT.get());
    }

    /** Normalize only when comparing stacks, including dormant storage and third-party transfers.
     * Hot stacks and all other components (especially forging progress) remain distinct.
     */
    public static void normalizeForComparison(ItemStack first, ItemStack second) {
        if (!ModDataComponents.HEAT.isBound()) return;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) {
            clearStoredHeat(first, server);
            clearStoredHeat(second, server);
        } else {
            Level level = clientLevel.get();
            clearExpired(first, level);
            clearExpired(second, level);
        }
    }

    private static void clearStoredHeat(ItemStack stack, MinecraftServer server) {
        var heat = stack.get(ModDataComponents.HEAT.get());
        if (heat == null) {
            if (stack.has(ModDataComponents.COOLING_TREATMENT.get())) clearColdState(stack);
            return;
        }
        if (heat.dimension.isEmpty()) {
            clearExpired(stack, server.overworld()); // Legacy timestamps have no dimension.
            return;
        }
        // Unknown or unloaded dimensions have no reliable clock. Keep the saved state.
        var id = ResourceLocation.tryParse(heat.dimension);
        if (id != null) clearExpired(stack, server.getLevel(ResourceKey.create(Registries.DIMENSION, id)));
    }

    public static void copy(ItemStack source, ItemStack target, Level level) {
        ItemHeat heat = source.get(ModDataComponents.HEAT.get());
        if (heat != null && celsius(source, level) > ThermalModel.AMBIENT)
            target.set(ModDataComponents.HEAT.get(), new ItemHeat((int)Math.ceil((celsius(source,level)-20)/(heat.maximumCelsius > 20 ? heat.maximumCelsius-20 : HeatTemperature.maximum(source)-20)*heat.capacity()), heat.capacity(), level.getGameTime(),
                    celsius(source, level), heat.maximumCelsius > ThermalModel.AMBIENT ? heat.maximumCelsius : HeatTemperature.maximum(source),
                    heat.multiplier, heat.endpoint, level.dimension().location().toString(), heat.medium));
    }
}
