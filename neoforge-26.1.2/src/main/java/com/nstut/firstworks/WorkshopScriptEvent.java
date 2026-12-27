package com.nstut.firstworks;

import net.neoforged.neoforge.fluids.FluidStack;

import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.ItemStack;
import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.kubejs.script.ScriptType;

public final class WorkshopScriptEvent implements KubeEvent {
    private final Object owner;
    private final ProcessSpec spec;
    private final ProcessRecipe recipe;
    private final boolean starting;
    private final Identifier recipeId;
    private final ItemStack input, result, catalyst;
    private final FluidStack inputFluid;

    private WorkshopScriptEvent(Object owner, boolean starting, String recipeId,
                                ItemStack input, ItemStack result, ItemStack catalyst) {
        this.owner = owner;
        this.starting = starting;
        this.recipeId = Identifier.parse(recipeId);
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
        return ScriptPlugin.HANDLERS.get(name).post(ScriptType.SERVER, event).interruptFalse() && start;
    }

    public net.minecraft.world.level.Level getLevel() {
        return owner instanceof net.minecraft.world.entity.player.Player ? ((net.minecraft.world.entity.player.Player) owner).level()
                : ((net.minecraft.world.level.block.entity.BlockEntity) owner).getLevel();
    }

    public net.minecraft.core.BlockPos getPos() {
        return owner instanceof net.minecraft.world.entity.player.Player ? ((net.minecraft.world.entity.player.Player) owner).blockPosition()
                : ((net.minecraft.world.level.block.entity.BlockEntity) owner).getBlockPos();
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
                data == null ? DataComponentPatch.EMPTY : (DataComponentPatch) data);
    }

    public FluidStack getInputFluid() { return inputFluid.copy(); }

    public FluidStack getOutputFluid() {
        BarrelRule rule = spec == null ? null : spec.barrel;
        if (rule == null || rule.produced == 0) return FluidStack.EMPTY;
        return new FluidStack(BarrelFluids.resolve(rule.outputFluid), input.getCount() / rule.count * rule.produced);
    }

    public Identifier getRecipeId() { return recipeId; }
    public ItemStack getInput() { return input.copy(); }
    public ItemStack getResult() { return result.copy(); }
    public ItemStack getCatalyst() { return catalyst.copy(); }
    public Object getBarrel() { return owner; }
    public Object getLoom() { return owner; }
    public Object getPlayer() { return owner; }
    public Object getMold() { return owner; }
    public boolean isHandheld() { return owner instanceof net.minecraft.world.entity.player.Player; }
    public Object getMortar() { return isHandheld() ? null : owner; }
    public Object getQuern() { return owner; }
    public Object getWorkshop() { return owner; }
}
