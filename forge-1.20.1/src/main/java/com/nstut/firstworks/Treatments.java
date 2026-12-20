package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

final class Treatments {
    private static CompoundTag data(ItemStack stack) {
        return stack.getTag();
    }

    private static void write(ItemStack stack, CompoundTag tag) {
        stack.setTag(tag);
    }

    static boolean locked(ItemStack stack) {
        CompoundTag tag = data(stack);
        return tag != null && tag.getBoolean("FirstworksLocked");
    }

    static String marker(ItemStack stack) {
        CompoundTag tag = data(stack);
        return tag == null ? "" : tag.getString("FirstworksMarker");
    }

    static void reset(ItemStack stack) {
        CompoundTag tag = data(stack);
        if (tag == null || tag.getString("FirstworksMedium").isEmpty()) return;
        tag.remove("FirstworksMedium");
        tag.remove("FirstworksTreatment");
        tag.remove("FirstworksCompletion");
        tag.remove("FirstworksFinished");
        write(stack, tag);
    }

    private static ItemStack candidate(Level level, ItemStack source, CoolingRule rule) {
        CompoundTag tag = data(source);
        int steps = tag.getInt("FirstworksWorked");
        int count = rule.candidateCount(source.getCount(), marker(source), steps);
        if (count <= 0) return ItemStack.EMPTY;
        ItemStack output;
        if (rule.result == null) output = source.copy();
        else {
            ItemStack template = WorkshopItems.INSTANCE.create(rule.result);
            if (template.isEmpty()) return ItemStack.EMPTY;
            output = template;
            output.setCount(count);
            write(output, tag.copy());
        }
        if (rule.patch != null) {
            if (rule.patch.damage >= 0) {
                if (rule.patch.damage >= output.getMaxDamage()) return ItemStack.EMPTY;
                output.setDamageValue(rule.patch.damage);
            }
            try {
                data(output).merge(net.minecraft.nbt.TagParser.parseTag(rule.patch.nbt(false)));
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException invalid) {
                return ItemStack.EMPTY;
            }
        }
        if (count > output.getMaxStackSize()) return ItemStack.EMPTY;
        if (steps != 0 && !ProcessRecipe.liveBatch(level, WorkshopItems.INSTANCE.id(source),
                WorkshopItems.INSTANCE.id(output), count, steps, tag.getString("FirstworksForge"))) return ItemStack.EMPTY;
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
        state.medium = tag.getString("FirstworksMedium");
        state.recipe = tag.getString("FirstworksTreatment");
        state.finished = tag.getBoolean("FirstworksFinished");
        state.completion = tag.getDouble("FirstworksCompletion");
        if (!state.needsUpdate(contact, degrees)) return stack;
        String item = WorkshopItems.INSTANCE.id(stack);
        java.util.List<CoolingRule> rules = ProcessRecipe.treatments(level, item);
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
