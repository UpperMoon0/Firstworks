package com.nstut.firstworks;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.*;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class AirPort implements IFluidHandler {
    private final Airflow.Port port;
    public AirPort(Airflow.Port port) { this.port = port; }

    public static boolean external(World level, BlockPos pos, Direction side) {
        if (!PortSettings.active.enableAirAutomation) return false;
        if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof HeatStationEntity) return false;
        return level.getBlockEntity(pos) != null && level.getBlockEntity(pos).getCapability(net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side).isPresent();
    }
    @Override public int getTanks() { return 1; }
    @Override public int getTankCapacity(int tank) { return tank == 0 ? port.capacity() : 0; }
    @Override public FluidStack getFluidInTank(int tank) { return stack(tank == 0 ? port.stored() : 0); }
    @Override public boolean isFluidValid(int tank, FluidStack fluid) { return tank == 0 && port.input && valid(fluid); }
    private boolean valid(FluidStack fluid) {
        return !fluid.isEmpty() && fluid.getTag() == null && (fluid.getFluid() == Tannin.air.get()
                 || BarrelFluids.tagged("firstworks:compressed_air", BarrelFluids.id(fluid.getFluid())));
    }
    private FluidStack stack(int n) { return n > 0 ? new FluidStack(Tannin.air.get(), n) : FluidStack.EMPTY; }
    @Override public int fill(FluidStack fluid, FluidAction action) {
        return valid(fluid) ? port.transfer(true, fluid.getAmount(), action.execute() ? Airflow.Tank::set : null) : 0;
    }
    @Override public FluidStack drain(FluidStack fluid, FluidAction action) {
        return valid(fluid) && fluid.getFluid() == Tannin.air.get() ? drain(fluid.getAmount(), action) : FluidStack.EMPTY;
    }
    @Override public FluidStack drain(int n, FluidAction action) {
        return stack(port.transfer(false, n, action.execute() ? Airflow.Tank::set : null));
    }
}
