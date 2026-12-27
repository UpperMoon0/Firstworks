package com.nstut.firstworks;

import net.minecraftforge.fluids.FluidStack;

import net.minecraft.util.ResourceLocation;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.item.ItemStack;
import dev.latvian.kubejs.event.EventJS;
import dev.latvian.kubejs.script.ScriptType;

public final class WorkshopScriptEvent extends EventJS {
    private final Object owner;
    private final ProcessSpec spec;
    private final ProcessRecipe recipe;
    private final boolean starting;
    private final ResourceLocation recipeId;
    private final ItemStack input, result, catalyst;
    private final FluidStack inputFluid;

    private WorkshopScriptEvent(Object owner, boolean starting, String recipeId,
                                ItemStack input, ItemStack result, ItemStack catalyst) {
        this.owner = owner;
        this.starting = starting;
        this.recipeId = new ResourceLocation(recipeId);
        this.input = input.copy();
        this.result = result.copy();
        this.catalyst = catalyst.copy();
        recipe = ProcessRecipe.named(getLevel(), recipeId);
        spec = recipe == null ? null : recipe.spec;
        inputFluid = captureInputFluid();
    }

    static boolean send(Object owner, String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
        WorkshopScriptEvent event = new WorkshopScriptEvent(owner, start, id, input, result, catalyst);
        String name = action + (start ? "Starting" : "Completed");
        event.post(ScriptType.SERVER, "firstworks." + name);
        return start && event.isCancelled();
    }

    @Override public boolean canCancel() { return starting; }

    public net.minecraft.world.World getLevel() {
        return owner instanceof net.minecraft.entity.player.PlayerEntity ? ((net.minecraft.entity.player.PlayerEntity) owner).level
                : ((net.minecraft.tileentity.TileEntity) owner).getLevel();
    }

    public net.minecraft.util.math.BlockPos getPos() {
        return owner instanceof net.minecraft.entity.player.PlayerEntity ? ((net.minecraft.entity.player.PlayerEntity) owner).blockPosition()
                : ((net.minecraft.tileentity.TileEntity) owner).getBlockPos();
    }

    public Object getRecipe() { return recipe; }

    public String getStation() {
        return spec == null || spec.manual == null ? "" : spec.manual.station;
    }

    private FluidStack captureInputFluid() {
        BarrelRule rule = spec == null ? null : spec.barrel;
        if (rule == null || !(owner instanceof WorkshopBarrelEntity)) return FluidStack.EMPTY;
        BarrelInventory<ItemStack> slots = ((WorkshopBarrelEntity) owner).slots;
        Object data = slots.eventFluidData;
        return new FluidStack(BarrelFluids.resolve(slots.eventFluid),
                input.getCount() / rule.count * rule.fluidCost,
                data == null ? null : ((CompoundNBT) data).copy());
    }

    public FluidStack getInputFluid() { return inputFluid.copy(); }

    public FluidStack getOutputFluid() {
        BarrelRule rule = spec == null ? null : spec.barrel;
        if (rule == null || rule.produced == 0) return FluidStack.EMPTY;
        return new FluidStack(BarrelFluids.resolve(rule.outputFluid), input.getCount() / rule.count * rule.produced);
    }

    public ResourceLocation getRecipeId() { return recipeId; }
    public ItemStack getInput() { return input.copy(); }
    public ItemStack getResult() { return result.copy(); }
    public ItemStack getCatalyst() { return catalyst.copy(); }
    public Object getBarrel() { return owner; }
    public Object getLoom() { return owner; }
    public Object getPlayer() { return owner; }
    public Object getMold() { return owner; }
    public boolean isHandheld() { return owner instanceof net.minecraft.entity.player.PlayerEntity; }
    public Object getMortar() { return isHandheld() ? null : owner; }
    public Object getQuern() { return owner; }
    public Object getWorkshop() { return owner; }
}
