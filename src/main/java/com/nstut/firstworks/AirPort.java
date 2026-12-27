package com.nstut.firstworks;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public final class AirPort implements IFluidHandler {
    private final Airflow.Port port;
    public AirPort(Airflow.Port port) { this.port = port; }

    public static boolean external(Level level, BlockPos pos, Direction side) {
        if (!FirstworksConfig.ENABLE_AIR_AUTOMATION.get()) return false;
        if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof com.nstut.firstworks.content.workshop.WorkshopBlockEntity) return false;
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side) != null;
    }
    @Override public int getTanks() { return 1; }
    @Override public int getTankCapacity(int tank) { return FirstworksConfig.ENABLE_AIR_AUTOMATION.get() && tank == 0 ? port.capacity() : 0; }
    @Override public FluidStack getFluidInTank(int tank) { return stack(FirstworksConfig.ENABLE_AIR_AUTOMATION.get() && tank == 0 ? port.stored() : 0); }
    @Override public boolean isFluidValid(int tank, FluidStack fluid) { return FirstworksConfig.ENABLE_AIR_AUTOMATION.get() && tank == 0 && port.input && valid(fluid); }
    private boolean valid(FluidStack fluid) {
        return !fluid.isEmpty() && fluid.getComponentsPatch().isEmpty() && (fluid.getFluid() == com.nstut.firstworks.registry.ModFluids.air.get()
                 || fluid.getFluid().defaultFluidState().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, Firstworks.id("compressed_air"))));
    }
    private FluidStack stack(int n) { return n > 0 ? new FluidStack(com.nstut.firstworks.registry.ModFluids.air.get(), n) : FluidStack.EMPTY; }
    @Override public int fill(FluidStack fluid, FluidAction action) {
        return FirstworksConfig.ENABLE_AIR_AUTOMATION.get() && valid(fluid) ? port.transfer(true, fluid.getAmount(), action.execute() ? Airflow.Tank::set : null) : 0;
    }
    @Override public FluidStack drain(FluidStack fluid, FluidAction action) {
        return valid(fluid) && fluid.getFluid() == com.nstut.firstworks.registry.ModFluids.air.get() ? drain(fluid.getAmount(), action) : FluidStack.EMPTY;
    }
    @Override public FluidStack drain(int n, FluidAction action) {
        if (!FirstworksConfig.ENABLE_AIR_AUTOMATION.get()) return FluidStack.EMPTY;
        return stack(port.transfer(false, n, action.execute() ? Airflow.Tank::set : null));
    }
}
