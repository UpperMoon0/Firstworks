package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import dev.latvian.kubejs.event.EventJS;
import dev.latvian.kubejs.script.ScriptType;

public final class WorkshopScriptEvent extends EventJS {
    private final Object owner;
    private final boolean starting;
    private final String recipeId;
    private final ItemStack input, result, catalyst;

    private WorkshopScriptEvent(Object owner, boolean starting, String recipeId,
                                ItemStack input, ItemStack result, ItemStack catalyst) {
        this.owner = owner;
        this.starting = starting;
        this.recipeId = recipeId;
        this.input = input.copy();
        this.result = result.copy();
        this.catalyst = catalyst.copy();
    }

    static boolean send(Object owner, String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
        WorkshopScriptEvent event = new WorkshopScriptEvent(owner, start, id, input, result, catalyst);
        String name = action + (start ? "Starting" : "Completed");
        event.post(ScriptType.SERVER, "firstworks." + name);
        return start && event.isCancelled();
    }

    @Override public boolean canCancel() { return starting; }

    public String getRecipeId() { return recipeId; }
    public ItemStack getInput() { return input.copy(); }
    public ItemStack getResult() { return result.copy(); }
    public ItemStack getCatalyst() { return catalyst.copy(); }
    public Object getBarrel() { return owner; }
    public Object getLoom() { return owner; }
    public Object getPlayer() { return owner; }
    public Object getMold() { return owner; }
    public Object getMortar() { return owner; }
    public Object getQuern() { return owner; }
    public Object getWorkshop() { return owner; }
}
