package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** Native NBT is parsed once per recipe and copied into each new result. */
final class StackPatch {
    private final NBTTagCompound tag;
    private final int damage;

    StackPatch(CoolingPatch patch) {
        damage = patch.damage;
        try {
            tag = net.minecraft.nbt.JsonToNBT.getTagFromJson(patch.nbt(true, key ->
                    net.minecraft.enchantment.Enchantment.getEnchantmentID(
                            net.minecraft.enchantment.Enchantment.getEnchantmentByLocation(key))));
        } catch (net.minecraft.nbt.NBTException invalid) {
            throw new com.google.gson.JsonParseException("Invalid result data", invalid);
        }
    }

    static boolean matches(ItemStack stack, ProcessIngredient condition) {
        if (stack.isEmpty()) return false;
        if (condition.nativeIngredient != null) return condition.nativeIngredient.matches(stack);
        StackPatch patch = condition.patch;
        if (patch.damage >= 0 && stack.getItemDamage() != patch.damage) return false;
        if (condition.strict) {
            ItemStack expected = apply(new ItemStack(stack.getItem()), patch);
            return !expected.isEmpty() && java.util.Objects.equals(expected.getTagCompound(), stack.getTagCompound());
        }
        return patch.tag.isEmpty() || net.minecraft.nbt.NBTUtil.areNBTEquals(patch.tag, stack.getTagCompound(), true);
    }

    static ItemStack apply(ItemStack stack, StackPatch patch) {
        if (patch == null || stack.isEmpty()) return stack;
        if (patch.damage >= 0) {
            if (patch.damage >= stack.getMaxDamage()) return ItemStack.EMPTY;
            stack.setItemDamage(patch.damage);
        }
        if (!patch.tag.isEmpty()) {
            NBTTagCompound data = stack.getTagCompound();
            if (data == null) data = new NBTTagCompound();
            data.merge(patch.tag);
            stack.setTagCompound(data);
        }
        return stack;
    }
}
