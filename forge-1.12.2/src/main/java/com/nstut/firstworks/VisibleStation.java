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
    ItemStack secondary = ItemStack.EMPTY;
    private QuernMotion runner;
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

    final ItemStack cool(ItemStack stack, long now, java.util.function.ToIntFunction<ItemStack> limit) {
        if (!HotItems.hasHeat(stack)) return stack;
        double degrees = HotItems.heat(stack, now);
        ItemStack updated = Treatments.observe(world, stack, CoolingProfiles.active.medium(CoolingProfiles.AIR),
                degrees, degrees, limit);
        boolean changed = (degrees <= 20 || now % 20 == 0 || updated != stack)
                && HotItems.carried(updated, now, Integer.toString(world.provider.getDimension()),
                        world.getBiome(pos).getDefaultTemperature(), false);
        if (updated != stack || changed) markDirty();
        return updated;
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
        tag.setInteger("Features", view.features);
        tag.setString("Secondary", view.secondary);
        if (!view.appearance(false).isEmpty()) tag.setString("FirstLook", view.appearance(false));
        if (view instanceof BarrelView) {
            BarrelView surface = (BarrelView) view;
            tag.setString("SurfaceFluid", surface.fluid);
            tag.setInteger("SurfaceAmount", surface.surfaceAmount);
            if (surface.surfaceData != null)
                tag.setTag("SurfaceData", ((NBTTagCompound) surface.surfaceData).copy());
        }
        if (!view.appearance(true).isEmpty()) tag.setString("SecondLook", view.appearance(true));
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
        StationView next = StationView.restore(tag.getString("Station"), tag.getString("Display"),
                tag.getInteger("Step"), tag.getInteger("Total"), tag.getInteger("Glow"), tag.getInteger("Crushes"),
                tag.getInteger("Features"), tag.getString("Secondary"),
                tag.getString("FirstLook"), tag.getString("SecondLook"), tag.getString("SurfaceFluid"),
                tag.getInteger("SurfaceAmount"),
                tag.hasKey("SurfaceData") ? tag.getCompoundTag("SurfaceData") : null);
        if (next.step != display.step || !next.item.equals(display.item)
                || next instanceof LoomView && next.grindingStart != display.grindingStart)
            changedAt = animate && world != null ? world.getTotalWorldTime() : Long.MIN_VALUE;
        if (!next.item.equals(display.item) || !next.appearance(false).equals(display.appearance(false)))
            visible = next.item.isEmpty() ? ItemStack.EMPTY : WorkshopItems.INSTANCE.display(next.item, next.appearance(false));
        if (!next.secondary.equals(display.secondary) || !next.appearance(true).equals(display.appearance(true)))
            secondary = next.secondary.isEmpty() ? ItemStack.EMPTY : WorkshopItems.INSTANCE.display(next.secondary, next.appearance(true));
        if ("quern".equals(next.station)) {
            boolean continuing = runner != null;
            if (!continuing) runner = new QuernMotion();
            runner.update(next.features, next.grindingStart, world == null ? 0 : world.getTotalWorldTime(), animate && continuing);
        }
        if (animate && next instanceof LoomView) ((LoomView) next).transition(display);
        display = next;
    }

    float facing() {
        if (this instanceof WorkshopBarrelEntity) return 0;
        if (world == null) return 0;
        String direction = world.getBlockState(pos).getValue(HeatStation.FACING).toString();
        switch (direction) {
            case "east": return -90;
            case "south": return 180;
            case "west": return 90;
            default: return 0;
        }
    }

    StationView.Part[] parts(float partial) {
        net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof ManualStation) {
            long now = world == null ? 0 : world.getTotalWorldTime();
            StationView.Part part = display.part(((ManualStation) state.getBlock()).name(), facing(), age(partial),
                    now + (double) partial, runner == null ? 0 : runner.rotation(now, partial));
            return part == null ? StationView.NONE : new StationView.Part[] {part};
        }
        return display.parts(facing(), age(partial));
    }

    float age(float partial) {
        return changedAt == Long.MIN_VALUE || world == null ? 10F : world.getTotalWorldTime() - changedAt + partial;
    }

    StationView.Pose pose(float partial) {
        return display.pose(age(partial));
    }
}
