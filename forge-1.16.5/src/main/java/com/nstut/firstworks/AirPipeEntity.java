package com.nstut.firstworks;

import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraft.util.Direction;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.tileentity.TileEntityType;

public final class AirPipeEntity extends TileEntity {
    public final Airflow.Tank air = new Airflow.Tank();
    { air.changed = this::setChanged; }
    static java.util.function.Supplier<TileEntityType<AirPipeEntity>> TYPE;
    public AirPipeEntity() { super(TYPE.get()); }
    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putInt("Air", air.amount);
        return tag;
    }
    @Override public void load(net.minecraft.block.BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        air.restore(tag.getInt("Air"), 0, PortSettings.active.airPipeCapacity);
    }
    AirPort port(net.minecraft.util.Direction side) {
        if (!PortSettings.active.enableAirAutomation) return null;
        return new AirPort(new Airflow.Port(PortSettings.active.airPipeCapacity,
                () -> !isRemoved() && level != null ? TuyereBlock.network(level, worldPosition) : new Airflow.Grid()));
    }
    private LazyOptional<AirPort> airHandler = LazyOptional.empty();
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && !isRemoved()) {
            AirPort handler = port(side);
            if (handler == null) return LazyOptional.empty();
            if (!airHandler.isPresent()) airHandler = LazyOptional.of(() -> handler);
            return airHandler.cast();
        }
        return super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() {
        super.invalidateCaps();
        airHandler.invalidate();
        airHandler = LazyOptional.empty();
    }
}
