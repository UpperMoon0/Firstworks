package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

final class Treatments {
    private static NBTTagCompound data(ItemStack stack) {
        return stack.getTagCompound();
    }

    private static void write(ItemStack stack, NBTTagCompound tag) {
        stack.setTagCompound(tag);
    }

    static boolean locked(ItemStack stack) {
        NBTTagCompound tag = data(stack);
        return tag != null && tag.getBoolean("FirstworksLocked");
    }

    static boolean coolBeforeHeating(ItemStack stack, double temperature) {
        NBTTagCompound tag = data(stack);
        return tag != null && (tag.getBoolean("FirstworksLocked") || !tag.getBoolean("FirstworksFinished")
                && !tag.getString("FirstworksTreatment").isEmpty()
                && temperature <= tag.getDouble("FirstworksCompletion"));
    }

    static String marker(ItemStack stack) {
        NBTTagCompound tag = data(stack);
        return tag == null ? "" : tag.getString("FirstworksMarker");
    }

    static boolean keepForMerge(ItemStack stack, boolean cold) {
        NBTTagCompound tag = data(stack);
        return tag != null && !tag.getString("FirstworksTreatment").isEmpty()
                && !(cold && tag.getBoolean("FirstworksFinished"));
    }

    static void reset(ItemStack stack) {
        NBTTagCompound tag = data(stack);
        if (tag == null || tag.getString("FirstworksMedium").isEmpty()) return;
        tag.removeTag("FirstworksMedium");
        tag.removeTag("FirstworksTreatment");
        tag.removeTag("FirstworksCompletion");
        tag.removeTag("FirstworksFinished");
        write(stack, tag);
    }

    private static ItemStack candidate(World level, ItemStack source, CoolingRule rule) {
        NBTTagCompound tag = data(source);
        int steps = tag.getInteger("FirstworksWorked");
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
        output = StackPatch.apply(output, rule.nativePatch);
        if (output.isEmpty()) return ItemStack.EMPTY;
        if (count > output.getMaxStackSize()) return ItemStack.EMPTY;
        if (steps != 0 && !LegacyProcesses.active.liveBatch(source, output, count, steps, tag.getString("FirstworksForge"))) return ItemStack.EMPTY;
        tag = data(output);
        if (rule.marker != null) tag.setString("FirstworksMarker", rule.marker);
        if (rule.locked) tag.setBoolean("FirstworksLocked", true);
        write(output, tag);
        return output;
    }

    static ItemStack observe(World level, ItemStack stack, CoolingProfiles.Profile contact,
                             double entry, double degrees, int limit) {
        return observe(level, stack, contact, entry, degrees, result -> limit);
    }

    static ItemStack observe(World level, ItemStack stack, CoolingProfiles.Profile contact,
                             double entry, double degrees, java.util.function.ToIntFunction<ItemStack> slotLimit) {
        if (!HotItems.hasHeat(stack)) return stack;
        NBTTagCompound tag = data(stack);
        CoolingRule.State state = new CoolingRule.State();
        state.medium = tag.getString("FirstworksMedium");
        state.recipe = tag.getString("FirstworksTreatment");
        state.finished = tag.getBoolean("FirstworksFinished");
        state.completion = tag.getDouble("FirstworksCompletion");
        if (!state.needsUpdate(contact, degrees)) return stack;
        String item = WorkshopItems.INSTANCE.id(stack);
        java.util.List<CoolingRule> rules = LegacyProcesses.active.treatments(item, stack);
        ItemStack updated = state.apply(rules, contact, entry, degrees,
                rule -> candidate(level, stack, rule), ItemStack::getCount, slotLimit, stack::copy);
        tag = data(updated);
        tag.setString("FirstworksMedium", state.medium);
        tag.setString("FirstworksTreatment", state.recipe);
        tag.setDouble("FirstworksCompletion", state.completion);
        tag.setBoolean("FirstworksFinished", state.finished);
        write(updated, tag);
        return updated;
    }
}
