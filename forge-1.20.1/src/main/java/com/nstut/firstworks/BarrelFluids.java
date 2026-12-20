package com.nstut.firstworks;

import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.FluidStack;

final class BarrelFluids implements IFluidHandler {
    private final WorkshopBarrelEntity barrel;
    private final BarrelProcess process;
    private final boolean input, output;

    static String id(net.minecraft.world.level.material.Fluid fluid) {
        return net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(fluid).toString();
    }

    static net.minecraft.world.level.material.Fluid resolve(String name) {
        net.minecraft.world.level.material.Fluid fluid = net.minecraftforge.registries.ForgeRegistries.FLUIDS.getValue(new net.minecraft.resources.ResourceLocation(name));
        return fluid == Fluids.EMPTY ? null : fluid;
    }

    static boolean tagged(String tag, String name) {
        net.minecraft.world.level.material.Fluid fluid = resolve(name);
        return fluid != null && fluid.defaultFluidState().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, new net.minecraft.resources.ResourceLocation(tag)));
    }

    BarrelFluids(WorkshopBarrelEntity barrel, Direction side) {
        this.barrel = barrel;
        this.process = barrel.slots.process;
        input = side != Direction.DOWN;
        output = side != Direction.UP;
    }

    private boolean supported(FluidStack resource) {
        return !resource.isEmpty();
    }

    private FluidStack contents(boolean bottom, int amount) {
        net.minecraft.world.level.material.Fluid fluid = amount > 0 ? resolve(process.fluid(bottom)) : null;
        return fluid == null ? FluidStack.EMPTY : new FluidStack(fluid, amount,
                bottom || process.inputData == null ? null : ((net.minecraft.nbt.CompoundTag) process.inputData).copy());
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
        net.minecraft.nbt.CompoundTag data = resource.getTag();
        int moved = process.transfer(false, id(resource.getFluid()), true, resource.getAmount(), action.execute(),
                data == null ? null : data.copy());
        if (action.execute() && moved > 0) barrel.inventoryChanged();
        return moved;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (barrel.locked() || !supported(resource)) return FluidStack.EMPTY;
        boolean bottom = resource.getTag() == null && output && process.brewed > 0 && process.outputId.equals(id(resource.getFluid()));
        if (!bottom && !input) return FluidStack.EMPTY;
        FluidStack result = contents(bottom, Math.min(resource.getAmount(), process.amount(bottom)));
        int moved = process.transfer(bottom, id(resource.getFluid()), false, resource.getAmount(), action.execute(), resource.getTag());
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
