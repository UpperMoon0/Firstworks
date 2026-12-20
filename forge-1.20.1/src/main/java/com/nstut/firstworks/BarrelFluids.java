package com.nstut.firstworks;

import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.FluidStack;

final class BarrelFluids implements IFluidHandler {
    private final WorkshopBarrelEntity barrel;
    private final BarrelProcess process;
    private final boolean input, output;

    BarrelFluids(WorkshopBarrelEntity barrel, Direction side) {
        this.barrel = barrel;
        this.process = barrel.slots.process;
        input = side != Direction.DOWN;
        output = side != Direction.UP;
    }

    private boolean solution(FluidStack resource) {
        return resource.getFluid() == Tannin.source.get();
    }

    private boolean supported(FluidStack resource) {
        return !resource.isEmpty() && !resource.hasTag() && (resource.getFluid() == Fluids.WATER || solution(resource));
    }

    private FluidStack contents(boolean bottom, int amount) {
        return amount == 0 ? FluidStack.EMPTY : new FluidStack(bottom || process.tannin > 0 ? Tannin.source.get() : Fluids.WATER, amount);
    }

    @Override public int getTanks() { return input && output ? 2 : 1; }

    @Override public FluidStack getFluidInTank(int tank) {
        if (tank < 0 || tank >= getTanks()) return FluidStack.EMPTY;
        boolean bottom = !input || tank == 1;
        return contents(bottom, process.amount(bottom));
    }

    @Override public int getTankCapacity(int tank) { return tank >= 0 && tank < getTanks() ? 4000 : 0; }

    @Override public boolean isFluidValid(int tank, FluidStack stack) {
        return input && tank == 0 && supported(stack);
    }

    @Override public int fill(FluidStack resource, FluidAction action) {
        if (!input || barrel.locked() || !supported(resource)) return 0;
        int moved = process.transfer(false, solution(resource), true, resource.getAmount(), action.execute());
        if (action.execute() && moved > 0) barrel.inventoryChanged();
        return moved;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (barrel.locked() || !supported(resource)) return FluidStack.EMPTY;
        boolean bottom = output && process.brewed > 0 && solution(resource);
        if (!bottom && !input) return FluidStack.EMPTY;
        FluidStack result = contents(bottom, Math.min(resource.getAmount(), process.amount(bottom)));
        int moved = process.transfer(bottom, solution(resource), false, resource.getAmount(), action.execute());
        if (moved == 0) return FluidStack.EMPTY;
        if (action.execute()) barrel.inventoryChanged();
        return result;
    }

    @Override public FluidStack drain(int amount, FluidAction action) {
        if (barrel.locked() || amount <= 0) return FluidStack.EMPTY;
        boolean bottom = output && process.brewed > 0;
        if (!bottom && !input) return FluidStack.EMPTY;
        return drain(contents(bottom, Math.min(amount, process.amount(bottom))), action);
    }
}
