package com.nstut.firstworks;

import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.crafting.ShapedRecipes;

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
        PortSettings settings = PortSettings.active;
        for (String name : new String[]{"fleece_dyeing", "wool_block", "textile_bed"})
            if (settings.disabledRecipe(name)) registry.remove(new net.minecraft.util.ResourceLocation("firstworks", name));
        if (!settings.enableMasonryProgression)
            for (String name : Progression.MASONRY.bound) registry.remove(new ResourceLocation("firstworks", name));
        for (String name : Progression.REPLACE.keySet()) {
            if (!settings.changeVanilla(name)) {
                registry.remove(new net.minecraft.util.ResourceLocation("firstworks", "progression/" + name));
                continue;
            }
            ResourceLocation generated = new ResourceLocation("firstworks", "progression/" + name);
            ResourceLocation vanilla = new ResourceLocation("minecraft", name);
            IRecipe recipe = registry.getValue(generated);
            if (!(recipe instanceof ShapedRecipes)) continue;
            ShapedRecipes shaped = (ShapedRecipes) recipe;
            registry.remove(generated);
            if (registry.containsKey(vanilla)) {
                registry.remove(vanilla);
                registry.register(new ShapedRecipes(shaped.getGroup(), shaped.getRecipeWidth(), shaped.getRecipeHeight(),
                        shaped.getIngredients(), shaped.getRecipeOutput().copy()).setRegistryName(vanilla));
            }
        }
        // Vanilla advancement rewards resolve recipe IDs even when a route is disabled.
        for (String name : Progression.REMOVE) {
            ResourceLocation id = new ResourceLocation("minecraft", name);
            if (!settings.changeVanilla(name) || !registry.containsKey(id)) continue;
            registry.remove(id);
            registry.register(new DisabledRoute().setRegistryName(id));
        }
    }

    static final class DisabledRoute extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
        @Override public boolean matches(InventoryCrafting grid, World world) { return false; }
        @Override public boolean canFit(int width, int height) { return false; }
        @Override public ItemStack getRecipeOutput() { return ItemStack.EMPTY; }
        @Override public ItemStack getCraftingResult(InventoryCrafting grid) { return ItemStack.EMPTY; }
        @Override public boolean isDynamic() { return true; }
    }

    public static final class Factory implements net.minecraftforge.common.crafting.IRecipeFactory {
        @Override public IRecipe parse(net.minecraftforge.common.crafting.JsonContext context, com.google.gson.JsonObject json) {
            String type = context.appendModId(json.get("type").getAsString());
            for (WorkshopCraft kind : WorkshopCraft.values())
                if (type.equals("firstworks:" + kind.id)) return new WorkshopRecipe(kind);
            throw new com.google.gson.JsonParseException("Unknown Firstworks crafting type " + type);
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
