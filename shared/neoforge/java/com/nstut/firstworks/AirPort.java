package com.nstut.firstworks;


import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public final class AirPort implements ResourceHandler<FluidResource> {
    private final Airflow.Port port;
    public AirPort(Airflow.Port port) { this.port = port; }

    public static boolean external(Level level, BlockPos pos, Direction side) {
        if (!PortSettings.active.enableAirAutomation) return false;
        if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof HeatStationEntity) return false;
        return level.getCapability(Capabilities.Fluid.BLOCK, pos, side) != null;
    }
    @Override public int size() { return 1; }
    @Override public FluidResource getResource(int index) {
        return port.stored() > 0 ? FluidResource.of(Tannin.air.get()) : FluidResource.EMPTY;
    }
    @Override public long getAmountAsLong(int index) { return port.stored(); }
    @Override public long getCapacityAsLong(int index, FluidResource resource) { return port.capacity(); }
    @Override public boolean isValid(int index, FluidResource resource) {
        return index == 0 && port.input && !resource.isEmpty() && resource.getComponentsPatch().isEmpty()
                && (resource.getFluid() == Tannin.air.get()
                || BarrelFluids.tagged("firstworks:compressed_air", BarrelFluids.id(resource.getFluid())));
    }
    @Override public int insert(int index, FluidResource resource, int amount, TransactionContext tx) {
        return isValid(index, resource) ? move(true, amount, tx) : 0;
    }
    @Override public int extract(int index, FluidResource resource, int amount, TransactionContext tx) {
        return index == 0 && resource.equals(FluidResource.of(Tannin.air.get())) ? move(false, amount, tx) : 0;
    }
    private int move(boolean fill, int amount, TransactionContext tx) {
        return port.transfer(fill, amount, (tank, value) -> {
            if (tank.journal == null) tank.journal = new Journal(tank);
            ((Journal)tank.journal).updateSnapshots(tx);
            tank.amount = value;
        });
    }

    // One journal per physical tank even when several faces participate in the same transaction.
    private static final class Journal extends SnapshotJournal<Integer> {
        final Airflow.Tank tank;
        Journal(Airflow.Tank tank) { this.tank = tank; }
        @Override protected Integer createSnapshot() { return tank.amount; }
        @Override protected void revertToSnapshot(Integer value) { tank.amount = value; }
        @Override protected void onRootCommit(Integer value) { tank.changed.run(); }
    }
}
