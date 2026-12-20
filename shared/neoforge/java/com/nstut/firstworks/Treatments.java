package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;

final class Treatments {
    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void write(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    static boolean locked(ItemStack stack) {
        CompoundTag tag = data(stack);
        return tag != null && tag.getBooleanOr("FirstworksLocked", false);
    }

    static boolean coolBeforeHeating(ItemStack stack, double temperature) {
        CompoundTag tag = data(stack);
        return tag.getBooleanOr("FirstworksLocked", false) || !tag.getBooleanOr("FirstworksFinished", false)
                && !tag.getStringOr("FirstworksTreatment", "").isEmpty()
                && temperature <= tag.getDoubleOr("FirstworksCompletion", 20);
    }

    static String marker(ItemStack stack) {
        CompoundTag tag = data(stack);
        return tag == null ? "" : tag.getStringOr("FirstworksMarker", "");
    }

    static boolean keepForMerge(ItemStack stack, boolean cold) {
        CompoundTag tag = data(stack);
        return tag != null && !tag.getStringOr("FirstworksTreatment", "").isEmpty()
                && !(cold && tag.getBooleanOr("FirstworksFinished", false));
    }

    static void reset(ItemStack stack) {
        CompoundTag tag = data(stack);
        if (tag == null || tag.getStringOr("FirstworksMedium", "").isEmpty()) return;
        tag.remove("FirstworksMedium");
        tag.remove("FirstworksTreatment");
        tag.remove("FirstworksCompletion");
        tag.remove("FirstworksFinished");
        write(stack, tag);
    }

    private static ItemStack candidate(Level level, ItemStack source, CoolingRule rule) {
        CompoundTag tag = data(source);
        int steps = tag.getIntOr("FirstworksWorked", 0);
        int count = rule.candidateCount(source.getCount(), marker(source), steps);
        if (count <= 0) return ItemStack.EMPTY;
        ItemStack output;
        if (rule.result == null) output = source.copy();
        else {
            ItemStack template = WorkshopItems.INSTANCE.create(rule.result);
            if (template.isEmpty()) return ItemStack.EMPTY;
            output = source.transmuteCopy(template.getItem(), count);
            if (rule.components != null) {
                var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                var patch = net.minecraft.core.component.DataComponentPatch.CODEC.parse(ops, rule.components).result();
                if (patch.isEmpty()) return ItemStack.EMPTY;
                output.applyComponents(patch.get());
                // Custom data may change, but a recipe cannot forge work history or erase a thermal lock.
                CompoundTag merged = data(output);
                for (String key : java.util.Set.copyOf(merged.keySet()))
                    if (key.startsWith("Firstworks")) merged.remove(key);
                for (String key : tag.keySet())
                    if (key.startsWith("Firstworks")) merged.put(key, tag.get(key).copy());
                write(output, merged);
            }
        }
        if (ItemStack.validateStrict(output).isError()) return ItemStack.EMPTY;
        if (steps != 0 && !ProcessRecipe.liveBatch(level, source, output, count, steps, tag.getStringOr("FirstworksForge", ""))) return ItemStack.EMPTY;
        tag = data(output);
        if (rule.marker != null) tag.putString("FirstworksMarker", rule.marker);
        if (rule.locked) tag.putBoolean("FirstworksLocked", true);
        write(output, tag);
        return output;
    }

    static ItemStack observe(Level level, ItemStack stack, CoolingProfiles.Profile contact,
                             double entry, double degrees, int limit) {
        return observe(level, stack, contact, entry, degrees, result -> limit);
    }

    static ItemStack observe(Level level, ItemStack stack, CoolingProfiles.Profile contact,
                             double entry, double degrees, java.util.function.ToIntFunction<ItemStack> slotLimit) {
        if (!HotItems.hasHeat(stack)) return stack;
        CompoundTag tag = data(stack);
        CoolingRule.State state = new CoolingRule.State();
        state.medium = tag.getStringOr("FirstworksMedium", "");
        state.recipe = tag.getStringOr("FirstworksTreatment", "");
        state.finished = tag.getBooleanOr("FirstworksFinished", false);
        state.completion = tag.getDoubleOr("FirstworksCompletion", 20);
        if (!state.needsUpdate(contact, degrees)) return stack;
        String item = WorkshopItems.INSTANCE.id(stack);
        java.util.List<CoolingRule> rules = ProcessRecipe.treatments(level, item, stack);
        ItemStack updated = state.apply(rules, contact, entry, degrees,
                rule -> candidate(level, stack, rule), ItemStack::getCount, slotLimit, stack::copy);
        tag = data(updated);
        tag.putString("FirstworksMedium", state.medium);
        tag.putString("FirstworksTreatment", state.recipe);
        tag.putDouble("FirstworksCompletion", state.completion);
        tag.putBoolean("FirstworksFinished", state.finished);
        write(updated, tag);
        return updated;
    }
}
