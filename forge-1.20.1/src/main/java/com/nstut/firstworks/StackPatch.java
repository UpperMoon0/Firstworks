package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;

/** Native NBT is parsed once per recipe and copied into each new result. */
final class StackPatch {
    private final CompoundTag tag;
    private final int damage;

    StackPatch(CoolingPatch patch) {
        damage = patch.damage;
        try {
            tag = net.minecraft.nbt.TagParser.parseTag(patch.nbt(false));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException invalid) {
            throw new com.google.gson.JsonParseException("Invalid result data", invalid);
        }
    }

    static boolean matches(ItemStack stack, ProcessIngredient condition) {
        if (stack.isEmpty()) return false;
        if (condition.nativeIngredient != null) return condition.nativeIngredient.matches(stack);
        StackPatch patch = condition.patch;
        if (patch.damage >= 0 && stack.getDamageValue() != patch.damage) return false;
        if (condition.strict) {
            ItemStack expected = apply(new ItemStack(stack.getItem()), patch);
            return !expected.isEmpty() && java.util.Objects.equals(expected.getTag(), stack.getTag());
        }
        return patch.tag.isEmpty() || net.minecraft.nbt.NbtUtils.compareNbt(patch.tag, stack.getTag(), true);
    }

    static ItemStack apply(ItemStack stack, StackPatch patch) {
        if (patch == null || stack.isEmpty()) return stack;
        if (patch.damage >= 0) {
            if (patch.damage >= stack.getMaxDamage()) return ItemStack.EMPTY;
            stack.setDamageValue(patch.damage);
        }
        if (!patch.tag.isEmpty()) {
            CompoundTag data = stack.getTag();
            if (data == null) data = new CompoundTag();
            data.merge(patch.tag);
            stack.setTag(data);
        }
        return stack;
    }
}
