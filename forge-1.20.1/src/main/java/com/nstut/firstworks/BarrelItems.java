package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraftforge.items.IItemHandler;

final class BarrelItems implements IItemHandler {
    private final WorkshopBarrelEntity barrel;
    private final boolean input, output;

    BarrelItems(WorkshopBarrelEntity barrel, Direction side) {
        this.barrel = barrel;
        input = side != Direction.DOWN;
        output = side != Direction.UP;
    }

    @Override public int getSlots() { return 3; }

    @Override public ItemStack getStackInSlot(int slot) {
        return slot == 0 ? barrel.slots.input.copy() : slot == 1 ? barrel.slots.output.copy() : slot == 2 ? barrel.slots.byproduct.copy() : ItemStack.EMPTY;
    }

    @Override public int getSlotLimit(int slot) { return 64; }

    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return input && slot == 0 && !barrel.locked() && barrel.slots.accept(stack, 1, true) > 0;
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!input || slot != 0 || barrel.locked()) return stack;
        int amount = barrel.slots.accept(stack, stack.getCount(), simulate);
        if (amount <= 0) return stack;
        if (!simulate) barrel.inventoryChanged();
        if (amount == stack.getCount()) return ItemStack.EMPTY;
        return barrel.slots.copy(stack, stack.getCount() - amount);
    }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!output || (slot != 1 && slot != 2) || barrel.locked() || amount <= 0) return ItemStack.EMPTY;
        ItemStack stack = slot == 1 ? barrel.slots.output : barrel.slots.byproduct;
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = barrel.slots.copy(stack, Math.min(stack.getCount(), amount));
        if (!simulate) {
            stack.shrink(result.getCount());
            barrel.inventoryChanged();
        }
        return result;
    }
}
