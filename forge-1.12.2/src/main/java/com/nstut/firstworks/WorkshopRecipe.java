package com.nstut.firstworks;

import net.minecraft.util.NonNullList;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistryEntry;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class WorkshopRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    @SubscribeEvent public static void register(RegistryEvent.Register<IRecipe> event) {
        net.minecraftforge.registries.IForgeRegistryModifiable<IRecipe> registry =
                (net.minecraftforge.registries.IForgeRegistryModifiable<IRecipe>) event.getRegistry();
        for (String name : Progression.REPLACE.keySet()) {
            if (registry.containsKey(new net.minecraft.util.ResourceLocation("firstworks", "progression/" + name)))
                registry.remove(new net.minecraft.util.ResourceLocation("minecraft", name));
        }
        for (String name : Progression.REMOVE) registry.remove(new net.minecraft.util.ResourceLocation("minecraft", name));
        for (WorkshopCraft kind : WorkshopCraft.values()) {
            event.getRegistry().register(new WorkshopRecipe(kind).setRegistryName("firstworks", kind.recipeId()));
        }
    }

    private WorkshopRecipe(WorkshopCraft kind) { this.kind = kind; }

    @Override public ItemStack getRecipeOutput() { return ItemStack.EMPTY; }
    @Override public boolean isDynamic() { return true; }

    private final WorkshopCraft kind;

    @Override public boolean canFit(int w, int h) { return kind.fits(w, h); }
    @Override public boolean matches(InventoryCrafting input, World level) { return !result(input).isEmpty(); }

    @Override public ItemStack getCraftingResult(InventoryCrafting input) {
        return result(input);
    }

    @Override public NonNullList<ItemStack> getRemainingItems(InventoryCrafting input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getSizeInventory(), ItemStack.EMPTY);
        if (kind != WorkshopCraft.SCRAPE) return remaining;
        for (int slot = 0; slot < remaining.size(); slot++) {
            ItemStack held = input.getStackInSlot(slot);
            if (!WorkshopItems.INSTANCE.knife(held)) continue;
            ItemStack knife = held.copy();
            knife.setCount(1);
            if (knife.isItemStackDamageable()) {
                int next = knife.getItemDamage() + 1;
                if (next > knife.getMaxDamage()) continue;
                knife.setItemDamage(next);
            }
            remaining.set(slot, knife);
        }
        return remaining;
    }

    private ItemStack result(InventoryCrafting input) {
        return kind.craft(input.getWidth(), input.getHeight(), input::getStackInSlot, WorkshopItems.INSTANCE, ItemStack.EMPTY);
    }
}
