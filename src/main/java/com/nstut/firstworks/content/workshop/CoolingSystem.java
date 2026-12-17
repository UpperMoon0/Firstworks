package com.nstut.firstworks.content.workshop;

import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.registry.ModDataComponents;
import com.nstut.firstworks.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import java.util.*;
import java.util.function.ToIntFunction;

public final class CoolingSystem {
    @FunctionalInterface public interface AmbientProvider { double multiplier(Level level, BlockPos pos); }
    private static AmbientProvider ambient = (level,pos) -> Math.max(0.5,Math.min(2,1.5 - level.getBiome(pos).value().getBaseTemperature()));
    private static final Map<Level,Map<Long,Long>> EFFECTS = new WeakHashMap<>();
    public static void setAmbientProvider(AmbientProvider provider) { ambient = Objects.requireNonNull(provider); }
    public static double ambientMultiplier(Level level,BlockPos pos) {
        if (!FirstworksConfig.ENABLE_AMBIENT_COOLING.get()) return 1;
        double value = ambient.multiplier(level,pos);
        return Double.isFinite(value) ? Math.max(0.5,Math.min(2,value)) : 1;
    }
    public static ItemStack observe(ItemStack stack,Level level,BlockPos pos,CoolingProfiles.Selected medium) {
        return observe(stack, level, pos, medium, ItemStack::getMaxStackSize);
    }

    static ItemStack observe(ItemStack stack, Level level, BlockPos pos, CoolingProfiles.Selected medium,
                             ToIntFunction<ItemStack> slotLimit) {
        return observe(stack, level, pos, medium, level.getGameTime() % 20 == 0, slotLimit);
    }

    // Inventory ticks have their own cadence. Always sample the carrier's current biome.
    public static ItemStack carried(ItemStack stack, Level level, BlockPos pos) {
        return carried(stack, level, pos, ItemStack::getMaxStackSize);
    }

    // A treatment already due on departure must fit the source slot before we adopt destination air.
    static ItemStack carried(ItemStack stack, Level level, BlockPos pos, ToIntFunction<ItemStack> sourceLimit) {
        return observe(stack, level, pos, CoolingProfiles.air(), true, sourceLimit);
    }

    private static ItemStack observe(ItemStack stack, Level level, BlockPos pos, CoolingProfiles.Selected medium,
                                     boolean sampleAmbient, ToIntFunction<ItemStack> slotLimit) {
        if (level.isClientSide || stack.isEmpty() || !stack.has(ModDataComponents.HEAT.get())) return stack;
        final ItemStack input = stack;
        var old = stack.get(ModDataComponents.HEAT.get());
        double temperature = ItemHeat.celsius(stack,level);
        var state = stack.get(ModDataComponents.COOLING_TREATMENT.get());
        // Never select a different recipe for a latched treatment, including after its recipe disappears.
        if (temperature > 20 && (state == null || state.recipe().isEmpty() && !state.medium().equals(medium.id()))) {
            var selected = level.getRecipeManager().getAllRecipesFor(ModRecipes.COOLING_TYPE.get()).stream()
                    .filter(h -> h.value().medium().equals(medium.id()) && eligible(h.value(), input, temperature, medium.profile().endpoint(), level))
                    .sorted(Comparator.<net.minecraft.world.item.crafting.RecipeHolder<CoolingRecipe>>comparingInt(h -> h.value().priority()).reversed()
                            .thenComparing(h -> h.id().toString())).findFirst();
            state = selected.map(h -> new CoolingTreatmentState(medium.id(),h.id().toString(),h.value().completion(),false))
                    .orElseGet(() -> new CoolingTreatmentState(medium.id(),"",20,false));
            stack.set(ModDataComponents.COOLING_TREATMENT.get(),state);
        }
        if (state != null && state.due(temperature)) {
            var latched = state;
            var recipe = level.getRecipeManager().getAllRecipesFor(ModRecipes.COOLING_TYPE.get()).stream()
                    .filter(h -> h.id().toString().equals(latched.recipe())
                            && h.value().medium().equals(latched.medium())).findFirst();
            // Recheck the destination slot only at completion. The workpiece may
            // have moved since selection, and the result can have a new item type.
            if (recipe.isPresent()) stack = candidate(recipe.get().value(), stack, level)
                    .filter(result -> result.getCount() <= slotLimit.applyAsInt(result)).orElse(stack);
            stack.set(ModDataComponents.COOLING_TREATMENT.get(),new CoolingTreatmentState(state.medium(),state.recipe(),state.completion(),true));
        }
        if (temperature <= 20) {
            stack.remove(ModDataComponents.HEAT.get());
            stack.remove(ModDataComponents.COOLING_TREATMENT.get());
        } else {
            double multiplier = medium.profile().multiplier();
            if (medium.profile().medium().equals("air")) {
                if (sampleAmbient || !old.medium().equals(medium.id())
                        || !old.dimension().equals(level.dimension().location().toString())) multiplier *= ambientMultiplier(level,pos);
                else multiplier = old.multiplier();
            }
            ItemHeat.profile(stack,level,multiplier,medium.profile().endpoint(),medium.id());
        }
        if (temperature > 100 && !medium.profile().medium().equals("air")
                && old.updatedAt() < level.getGameTime() && old.multiplier() > 1 && old.temperatureCelsius() > temperature)
            effects(level,pos,!medium.profile().solid());
        return stack;
    }
    private static boolean eligible(CoolingRecipe recipe, ItemStack stack, double temperature, double endpoint, Level level) {
        return temperature >= recipe.minimumEntry() && recipe.completion() >= endpoint
                && candidate(recipe, stack, level).isPresent();
    }

    // Build on a detached stack at selection and again at completion. Transfers or a
    // datapack reload can change the inputs or the effective output limit in between.
    private static Optional<ItemStack> candidate(CoolingRecipe recipe, ItemStack input, Level level) {
        if (!recipe.ingredient().test(input) || input.getCount() % recipe.count() != 0
                || recipe.excludedMarker().filter(m -> m.equals(input.get(ModDataComponents.THERMAL_MARKER.get()))).isPresent()) {
            return Optional.empty();
        }
        var progress = input.get(ModDataComponents.FORGE_PROGRESS.get());
        ItemStack output;
        if (recipe.result().isPresent()) {
            if (progress != null && !recipe.preserveForgeProgress()) return Optional.empty();
            var result = recipe.result().get();
            long count = (long) result.getCount() * (input.getCount() / recipe.count());
            if (count > Integer.MAX_VALUE) return Optional.empty();
            output = input.transmuteCopy(result.getItem(), (int) count);
            output.applyComponents(result.getComponentsPatch());
            output.set(ModDataComponents.HEAT.get(), input.get(ModDataComponents.HEAT.get()));
            if (progress != null) output.set(ModDataComponents.FORGE_PROGRESS.get(), progress);
        } else {
            output = input.copy();
        }
        recipe.marker().ifPresent(marker -> output.set(ModDataComponents.THERMAL_MARKER.get(), marker));
        if (recipe.blockReheating()) output.set(ModDataComponents.BLOCK_REHEATING.get(), true);
        if (ItemStack.validateComponents(output.getComponents()).isError()
                || output.getCount() > output.getMaxStackSize()) return Optional.empty();

        // A result patch cannot invent a strike. Existing progress belongs to exactly
        // one complete batch of the same live recipe, even after a datapack reload.
        if (progress != null) {
            var id = ResourceLocation.tryParse(progress.recipe());
            if (id == null || level.getRecipeManager().byKey(id)
                    .filter(holder -> progress.matches(holder, input) && progress.matches(holder, output)).isEmpty()) {
                return Optional.empty();
            }
        } else if (output.has(ModDataComponents.FORGE_PROGRESS.get())) {
            return Optional.empty();
        }
        return Optional.of(output);
    }

    private static void effects(Level level,BlockPos pos,boolean bubbles) {
        if (!(level instanceof ServerLevel server)) return;
        var positions = EFFECTS.computeIfAbsent(level,l -> new HashMap<>());
        long now = level.getGameTime();
        if (now - positions.getOrDefault(pos.asLong(),now-20) < 20) return;
        if (positions.size() >= 4096) {
            positions.entrySet().removeIf(e -> now-e.getValue()>40);
            if (positions.size() >= 4096 && !positions.containsKey(pos.asLong())) return;
        }
        positions.put(pos.asLong(),now);
        server.sendParticles(ParticleTypes.CLOUD,pos.getX()+0.5,pos.getY()+0.7,pos.getZ()+0.5,3,0.15,0.15,0.15,0.01);
        if (bubbles) server.sendParticles(ParticleTypes.BUBBLE_POP,pos.getX()+0.5,pos.getY()+0.6,pos.getZ()+0.5,2,0.1,0.1,0.1,0.01);
        level.playSound(null,pos,SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,0.15f,1.6f);
    }
    private CoolingSystem() {}
}
