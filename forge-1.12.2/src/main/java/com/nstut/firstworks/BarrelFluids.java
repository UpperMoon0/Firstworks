package com.nstut.firstworks;

import net.minecraft.util.EnumFacing;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.capability.*;
import net.minecraftforge.fluids.FluidStack;

final class BarrelFluids implements IFluidHandler {
    private final WorkshopBarrelEntity barrel;
    private final BarrelProcess process;
    private final boolean input, output;

    BarrelFluids(WorkshopBarrelEntity barrel, EnumFacing side) {
        this.barrel = barrel;
        this.process = barrel.slots.process;
        input = side != EnumFacing.DOWN;
        output = side != EnumFacing.UP;
    }

    private boolean solution(FluidStack resource) {
        return resource.getFluid() == Tannin.block.getFluid();
    }

    private boolean supported(FluidStack resource) {
        return resource != null && resource.amount > 0 && resource.tag == null && (resource.getFluid() == FluidRegistry.WATER || solution(resource));
    }

    private FluidStack contents(boolean bottom, int amount) {
        return amount == 0 ? null : new FluidStack(bottom || process.tannin > 0 ? Tannin.block.getFluid() : FluidRegistry.WATER, amount);
    }

    @Override public IFluidTankProperties[] getTankProperties() {
        IFluidTankProperties[] tanks = new IFluidTankProperties[input && output ? 2 : 1];
        if (input) tanks[0] = new FluidTankProperties(contents(false, process.amount(false)), 4000, !barrel.locked(), !barrel.locked());
        if (output) tanks[tanks.length - 1] = new FluidTankProperties(contents(true, process.brewed), 4000, false, !barrel.locked());
        return tanks;
    }

    @Override public int fill(FluidStack resource, boolean action) {
        if (!input || barrel.locked() || !supported(resource)) return 0;
        int moved = process.transfer(false, solution(resource), true, resource.amount, action);
        if (action && moved > 0) barrel.inventoryChanged();
        return moved;
    }

    @Override public FluidStack drain(FluidStack resource, boolean action) {
        if (barrel.locked() || !supported(resource)) return null;
        boolean bottom = output && process.brewed > 0 && solution(resource);
        if (!bottom && !input) return null;
        FluidStack result = contents(bottom, Math.min(resource.amount, process.amount(bottom)));
        int moved = process.transfer(bottom, solution(resource), false, resource.amount, action);
        if (moved == 0) return null;
        if (action) barrel.inventoryChanged();
        return result;
    }

    @Override public FluidStack drain(int amount, boolean action) {
        if (barrel.locked() || amount <= 0) return null;
        boolean bottom = output && process.brewed > 0;
        if (!bottom && !input) return null;
        return drain(contents(bottom, Math.min(amount, process.amount(bottom))), action);
    }
}
