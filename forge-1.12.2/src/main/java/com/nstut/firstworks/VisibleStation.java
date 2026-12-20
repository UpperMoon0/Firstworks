package com.nstut.firstworks;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.network.NetworkManager;
import net.minecraft.item.ItemStack;

abstract class VisibleStation extends TileEntity {
    private StationView sent = StationView.EMPTY;
    StationView display = StationView.EMPTY;
    ItemStack visible = ItemStack.EMPTY;
    long changedAt = Long.MIN_VALUE;

    abstract StationView snapshot();

    final void visualChanged() {
        if (world == null || world.isRemote || isInvalid()) return;
        StationView next = snapshot();
        if (sent.same(next)) return;
        sent = next;
        net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 2);
    }

    final void inventoryChanged() {
        markDirty();
        visualChanged();
    }

    @Override public NBTTagCompound getUpdateTag() {
        StationView view = snapshot();
        sent = view;
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("x", pos.getX());
        tag.setInteger("y", pos.getY());
        tag.setInteger("z", pos.getZ());
        tag.setString("Station", view.station);
        tag.setString("Display", view.item);
        tag.setInteger("Step", view.step);
        tag.setInteger("Total", view.total);
        tag.setInteger("Glow", view.glow);
        tag.setInteger("Crushes", view.grindingStart);
        return tag;
    }

    @Override public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override public void handleUpdateTag(NBTTagCompound tag) { updateDisplay(tag, false); }

    @Override public void onDataPacket(NetworkManager connection, SPacketUpdateTileEntity packet) {
        updateDisplay(packet.getNbtCompound(), true);
    }

    private void updateDisplay(NBTTagCompound tag, boolean animate) {
        if (tag == null) return;
        StationView next = new StationView(tag.getString("Station"), tag.getString("Display"),
                tag.getInteger("Step"), tag.getInteger("Total"), tag.getInteger("Glow"), tag.getInteger("Crushes"));
        if (next.step != display.step || !next.item.equals(display.item))
            changedAt = animate && world != null ? world.getTotalWorldTime() : Long.MIN_VALUE;
        if (!next.item.equals(display.item))
            visible = next.item.isEmpty() ? ItemStack.EMPTY : WorkshopItems.INSTANCE.create(next.item);
        display = next;
    }

    float facing() {
        if (world == null) return 0;
        String direction = world.getBlockState(pos).getValue(HeatStation.FACING).toString();
        switch (direction) {
            case "east": return -90;
            case "south": return 180;
            case "west": return 90;
            default: return 0;
        }
    }

    StationView.Part part(float partial) {
        net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof ManualStation)
            return display.part(((ManualStation) state.getBlock()).name(), facing(), age(partial));
        if (state.getBlock() instanceof HeatStation && HeatStation.kind(state) == HeatInventory.Station.KILN
                && state.getValue(HeatStation.LIGHT) > 0)
            return display.part("kiln", facing(), age(partial));
        return null;
    }

    private float age(float partial) {
        return changedAt == Long.MIN_VALUE || world == null ? 5F : world.getTotalWorldTime() - changedAt + partial;
    }

    StationView.Pose pose(float partial) {
        return display.pose(age(partial));
    }
}
