package com.nstut.firstworks;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

final class StationItems implements ResourceHandler<ItemResource> {
    private final Journal journal;
    private final Direction side;

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, ManualStation.TYPE.get(),
                (station, side) -> new StationItems(station.journal, side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, WeavingLoom.TYPE.get(),
                (station, side) -> new StationItems(station.journal, side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, HeatStation.TYPE.get(),
                (station, side) -> new StationItems(station.journal, side));
    }

    static final class Journal extends SnapshotJournal<Runnable> {
        final StationSlots<ItemStack> inventory;
        Journal(StationSlots<ItemStack> inventory) { this.inventory = inventory; }
        @Override protected Runnable createSnapshot() { return inventory.snapshot(); }
        @Override protected void revertToSnapshot(Runnable undo) { undo.run(); }
        @Override protected void onRootCommit(Runnable original) { inventory.commit(); }
    }

    StationItems(Journal journal, Direction side) {
        this.journal = journal;
        this.side = side;
    }

    @Override public int size() { return journal.inventory.size(); }
    @Override public ItemResource getResource(int index) { return ItemResource.of(journal.inventory.preview(index)); }
    @Override public long getAmountAsLong(int index) { return journal.inventory.preview(index).getCount(); }
    @Override public long getCapacityAsLong(int index, ItemResource resource) {
        return resource.isEmpty() ? journal.inventory.slotLimit(index)
                : journal.inventory.resourceLimit(index, resource.toStack());
    }
    @Override public boolean isValid(int index, ItemResource resource) {
        if (resource.isEmpty()) return false;
        // ItemResource carries no count. Use the complete recorded batch for the validity probe.
        int size = resource.toStack().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getIntOr("FirstworksBatch", 1);
        return size >= 1 && size <= Math.min(64, resource.getMaxStackSize())
                && journal.inventory.insert(index, resource.toStack(size), size, side == Direction.DOWN, true) > 0;
    }

    @Override public int insert(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (amount <= 0 || resource.isEmpty()) return 0;
        journal.updateSnapshots(tx);
        return journal.inventory.insert(index, resource.toStack(Math.min(resource.getMaxStackSize(), amount)), amount, side == Direction.DOWN, false);
    }

    @Override public int extract(int index, ItemResource resource, int amount, TransactionContext tx) {
        if (amount <= 0 || resource.isEmpty()) return 0;
        ItemStack stack = journal.inventory.preview(index);
        if (!resource.matches(stack)) return 0;
        journal.updateSnapshots(tx);
        return journal.inventory.extract(index, amount, side == Direction.UP, false, stack);
    }
}
