package com.nstut.firstworks;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.Connection;
import net.minecraft.world.item.ItemStack;

abstract class VisibleStation extends BlockEntity {
    private StationView sent = StationView.EMPTY;
    StationView display = StationView.EMPTY;
    ItemStack visible = ItemStack.EMPTY;
    long changedAt = Long.MIN_VALUE;

    VisibleStation(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                   net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        super(type, pos, state);
    }

    abstract StationView snapshot();

    final void visualChanged() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        StationView next = snapshot();
        if (sent.same(next)) return;
        sent = next;
        net.minecraft.world.level.block.state.BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 2);
    }

    final void inventoryChanged() {
        setChanged();
        visualChanged();
    }

    @Override public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        StationView view = snapshot();
        sent = view;
        CompoundTag tag = new CompoundTag();
        tag.putString("Station", view.station);
        tag.putString("Display", view.item);
        tag.putInt("Step", view.step);
        tag.putInt("Total", view.total);
        tag.putInt("Glow", view.glow);
        tag.putInt("Crushes", view.grindingStart);
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void handleUpdateTag(net.minecraft.world.level.storage.ValueInput tag) { updateDisplay(tag, false); }

    @Override public void onDataPacket(Connection connection, net.minecraft.world.level.storage.ValueInput tag) {
        updateDisplay(tag, true);
    }

    private void updateDisplay(net.minecraft.world.level.storage.ValueInput tag, boolean animate) {
        if (tag == null) return;
        StationView next = new StationView(tag.getStringOr("Station", ""), tag.getStringOr("Display", ""),
                tag.getIntOr("Step", 0), tag.getIntOr("Total", 0), tag.getIntOr("Glow", 0), tag.getIntOr("Crushes", 0));
        if (next.step != display.step || !next.item.equals(display.item))
            changedAt = animate && level != null ? level.getGameTime() : Long.MIN_VALUE;
        if (!next.item.equals(display.item))
            visible = next.item.isEmpty() ? ItemStack.EMPTY : WorkshopItems.INSTANCE.create(next.item);
        display = next;
    }

    float facing() {
        if (level == null) return 0;
        String direction = getBlockState().getValue(HeatStation.FACING).toString();
        switch (direction) {
            case "east": return -90;
            case "south": return 180;
            case "west": return 90;
            default: return 0;
        }
    }

    StationView.Part part(float partial) {
        net.minecraft.world.level.block.state.BlockState state = getBlockState();
        if (state.getBlock() instanceof ManualStation)
            return display.part(((ManualStation) state.getBlock()).name(), facing(), age(partial));
        if (state.getBlock() instanceof HeatStation && HeatStation.kind(state) == HeatInventory.Station.KILN
                && state.getValue(HeatStation.LIGHT) > 0)
            return display.part("kiln", facing(), age(partial));
        return null;
    }

    private float age(float partial) {
        return changedAt == Long.MIN_VALUE || level == null ? 5F : level.getGameTime() - changedAt + partial;
    }

    StationView.Pose pose(float partial) {
        return display.pose(age(partial));
    }
}
