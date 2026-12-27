package com.nstut.firstworks;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;

public final class AirPipeEntity extends TileEntity {
    public final Airflow.Tank air = new Airflow.Tank();
    { air.changed = this::markDirty; }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Air", air.amount);
        return tag;
    }
    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        air.restore(tag.getInteger("Air"), 0, PortSettings.active.airPipeCapacity);
    }
    AirPort port(net.minecraft.util.EnumFacing side) {
        if (!PortSettings.active.enableAirAutomation) return null;
        return new AirPort(new Airflow.Port(PortSettings.active.airPipeCapacity,
                () -> !isInvalid() && world != null ? TuyereBlock.network(world, pos) : new Airflow.Grid()));
    }
    @Override public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?> cap, net.minecraft.util.EnumFacing side) {
        return PortSettings.active.enableAirAutomation && cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY || super.hasCapability(cap, side);
    }
    @Override public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.util.EnumFacing side) {
        if (PortSettings.active.enableAirAutomation && cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) return net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(port(side));
        return super.getCapability(cap, side);
    }
}
