package com.nstut.firstworks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.ItemStack;

/** Decode with the recipe's registry context. Apply only after item components are bound. */
record StackPatch(DataComponentPatch value) {
    StackPatch(JsonObject data, DynamicOps<JsonElement> ops) {
        this(DataComponentPatch.CODEC.parse(ops, data).getOrThrow());
    }

    static boolean matches(ItemStack stack, ProcessIngredient condition) {
        if (stack.isEmpty()) return false;
        if (condition.nativeIngredient != null) return condition.nativeIngredient.matches(stack);
        ItemStack expected = condition.strict ? new ItemStack(stack.getItem()) : stack.copy();
        expected.applyComponents(condition.patch.value);
        return ItemStack.isSameItemSameComponents(stack, expected);
    }

    static ItemStack apply(ItemStack stack, StackPatch patch) {
        if (patch == null || stack.isEmpty()) return stack;
        stack.applyComponents(patch.value);
        return ItemStack.validateStrict(stack).isError() ? ItemStack.EMPTY : stack;
    }
}
