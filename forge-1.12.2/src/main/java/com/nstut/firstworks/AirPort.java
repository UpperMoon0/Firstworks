package com.nstut.firstworks;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.*;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class AirPort implements IFluidHandler {
    private final Airflow.Port port;
    public AirPort(Airflow.Port port) { this.port = port; }

    public static boolean external(World level, BlockPos pos, EnumFacing side) {
        if (!PortSettings.active.enableAirAutomation) return false;
        if (!level.isBlockLoaded(pos) || level.getTileEntity(pos) instanceof HeatStationEntity) return false;
        return level.getTileEntity(pos) != null && level.getTileEntity(pos).hasCapability(net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side);
    }
    @Override public IFluidTankProperties[] getTankProperties() {
        return new IFluidTankProperties[]{new FluidTankProperties(stack(port.stored()), port.capacity(), port.input, port.output)};
    }
    private boolean valid(FluidStack fluid) {
        return fluid != null && fluid.amount > 0 && fluid.tag == null && (fluid.getFluid() == FluidRegistry.getFluid("compressed_air")
                );
    }
    private FluidStack stack(int n) { return n > 0 ? new FluidStack(FluidRegistry.getFluid("compressed_air"), n) : null; }
    @Override public int fill(FluidStack fluid, boolean action) {
        return valid(fluid) ? port.transfer(true, fluid.amount, action ? Airflow.Tank::set : null) : 0;
    }
    @Override public FluidStack drain(FluidStack fluid, boolean action) {
        return valid(fluid) && fluid.getFluid() == FluidRegistry.getFluid("compressed_air") ? drain(fluid.amount, action) : null;
    }
    @Override public FluidStack drain(int n, boolean action) {
        return stack(port.transfer(false, n, action ? Airflow.Tank::set : null));
    }
}
