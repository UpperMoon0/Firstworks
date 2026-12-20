package com.nstut.firstworks;

import net.minecraft.util.EnumFacing;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.capability.*;
import net.minecraftforge.fluids.FluidStack;

final class BarrelFluids implements IFluidHandler {
    private final WorkshopBarrelEntity barrel;
    private final BarrelProcess process;
    private final boolean input, output;

    static String id(net.minecraftforge.fluids.Fluid fluid) {
        if (fluid == FluidRegistry.WATER) return BarrelRule.WATER;
        if (fluid == FluidRegistry.LAVA) return "minecraft:lava";
        if (fluid == Tannin.block.getFluid()) return BarrelRule.TANNIN;
        return FluidRegistry.getDefaultFluidName(fluid);
    }

    static net.minecraftforge.fluids.Fluid resolve(String name) {
        if (BarrelRule.WATER.equals(name)) return FluidRegistry.WATER;
        if ("minecraft:lava".equals(name)) return FluidRegistry.LAVA;
        if (BarrelRule.TANNIN.equals(name)) return Tannin.block.getFluid();
        net.minecraftforge.fluids.Fluid fluid = FluidRegistry.getFluid(name.substring(name.indexOf(':') + 1));
        return fluid != null && name.equals(id(fluid)) ? fluid : null;
    }

    static boolean tagged(String tag, String name) {
        return ("minecraft:water".equals(tag) || "minecraft:lava".equals(tag)) && tag.equals(name);
    }

    BarrelFluids(WorkshopBarrelEntity barrel, EnumFacing side) {
        this.barrel = barrel;
        this.process = barrel.slots.process;
        input = side != EnumFacing.DOWN;
        output = side != EnumFacing.UP;
    }

    private boolean supported(FluidStack resource) {
        return resource != null && resource.amount > 0;
    }

    private FluidStack contents(boolean bottom, int amount) {
        net.minecraftforge.fluids.Fluid fluid = amount > 0 ? resolve(process.fluid(bottom)) : null;
        return fluid == null ? null : new FluidStack(fluid, amount,
                bottom || process.inputData == null ? null : ((net.minecraft.nbt.NBTTagCompound) process.inputData).copy());
    }

    @Override public IFluidTankProperties[] getTankProperties() {
        IFluidTankProperties[] tanks = new IFluidTankProperties[input && output ? 2 : 1];
        if (input) tanks[0] = new FluidTankProperties(contents(false, process.amount(false)), 4000, !barrel.locked(), !barrel.locked());
        if (output) tanks[tanks.length - 1] = new FluidTankProperties(contents(true, process.brewed), 4000, false, !barrel.locked());
        return tanks;
    }

    @Override public int fill(FluidStack resource, boolean action) {
        if (!input || barrel.locked() || !supported(resource)) return 0;
        net.minecraft.nbt.NBTTagCompound data = resource.tag;
        int moved = process.transfer(false, id(resource.getFluid()), true, resource.amount, action,
                data == null ? null : data.copy());
        if (action && moved > 0) barrel.inventoryChanged();
        return moved;
    }

    @Override public FluidStack drain(FluidStack resource, boolean action) {
        if (barrel.locked() || !supported(resource)) return null;
        boolean bottom = resource.tag == null && output && process.brewed > 0 && process.outputId.equals(id(resource.getFluid()));
        if (!bottom && !input) return null;
        FluidStack result = contents(bottom, Math.min(resource.amount, process.amount(bottom)));
        int moved = process.transfer(bottom, id(resource.getFluid()), false, resource.amount, action, resource.tag);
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
