package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.items.IItemHandler;

final class StationItems implements IItemHandler {
    private final StationSlots<ItemStack> inventory;
    private final EnumFacing side;

    StationItems(StationSlots<ItemStack> inventory, EnumFacing side) {
        this.inventory = inventory;
        this.side = side;
    }

    @Override public int getSlots() { return inventory.size(); }
    @Override public ItemStack getStackInSlot(int slot) { return inventory.get(slot).copy(); }
    @Override public int getSlotLimit(int slot) { return inventory.slotLimit(slot); }
    @Override public boolean isItemValid(int slot, ItemStack stack) {
        return inventory.insert(slot, stack, stack.getCount(), side == EnumFacing.DOWN, true) > 0;
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int amount = inventory.insert(slot, stack, stack.getCount(), side == EnumFacing.DOWN, simulate);
        if (amount <= 0) return stack;
        if (!simulate) inventory.commit();
        ItemStack remainder = stack.copy();
        remainder.shrink(amount);
        return remainder.isEmpty() ? ItemStack.EMPTY : remainder;
    }

    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack stack = inventory.preview(slot);
        int taken = inventory.extract(slot, amount, side == EnumFacing.UP, simulate, stack);
        if (taken <= 0) return ItemStack.EMPTY;
        if (!simulate) inventory.commit();
        ItemStack result = stack.copy();
        result.setCount(taken);
        return result;
    }
}
