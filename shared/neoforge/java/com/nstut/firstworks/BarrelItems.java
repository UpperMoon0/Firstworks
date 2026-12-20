package com.nstut.firstworks;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

final class BarrelItems implements ResourceHandler<ItemResource> {
    private final WorkshopBarrelEntity barrel;
    private final boolean input, output;

    BarrelItems(WorkshopBarrelEntity barrel, Direction side) {
        this.barrel = barrel;
        input = side != Direction.DOWN;
        output = side != Direction.UP;
    }

    private ItemStack slot(int index) {
        return switch (index) {
            case 0 -> barrel.slots.input;
            case 1 -> barrel.slots.output;
            default -> throw new IndexOutOfBoundsException(index);
        };
    }

    @Override public int size() { return 2; }
    @Override public ItemResource getResource(int index) { return ItemResource.of(slot(index)); }
    @Override public long getAmountAsLong(int index) { return slot(index).getCount(); }
    @Override public long getCapacityAsLong(int index, ItemResource resource) {
        return resource.isEmpty() ? 64 : Math.min(64, resource.getMaxStackSize());
    }

    @Override public boolean isValid(int index, ItemResource resource) {
        return index == 0 && input && !resource.isEmpty() && !barrel.locked()
                && barrel.slots.accept(resource.toStack(), 1, true) > 0;
    }

    @Override public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (amount <= 0 || !isValid(index, resource)) return 0;
        barrel.journal.updateSnapshots(tx);
        return barrel.slots.accept(resource.toStack(), amount, false);
    }

    @Override public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (index != 1 || !output || amount <= 0 || barrel.locked() || resource.isEmpty()
                || !resource.matches(slot(index))) return 0;
        barrel.journal.updateSnapshots(tx);
        int taken = Math.min(amount, slot(index).getCount());
        slot(index).shrink(taken);
        if (slot(index).isEmpty()) barrel.slots.output = ItemStack.EMPTY;
        return taken;
    }
}
