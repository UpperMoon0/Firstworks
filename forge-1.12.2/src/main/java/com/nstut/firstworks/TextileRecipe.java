package com.nstut.firstworks;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistryEntry;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class TextileRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    @SubscribeEvent public static void register(RegistryEvent.Register<IRecipe> event) {
        for (TextileCraft kind : TextileCraft.values()) {
            event.getRegistry().register(new TextileRecipe(kind).setRegistryName("firstworks", kind.id));
        }
    }

    private TextileRecipe(TextileCraft kind) { this.kind = kind; }

    @Override public ItemStack getRecipeOutput() { return ItemStack.EMPTY; }
    @Override public boolean isDynamic() { return true; }

    private final TextileCraft kind;

    @Override public boolean canFit(int w, int h) { return kind.fits(w, h); }
    @Override public boolean matches(InventoryCrafting input, World level) { return !result(input).isEmpty(); }

    @Override public ItemStack getCraftingResult(InventoryCrafting input) {
        return result(input);
    }

    private ItemStack result(InventoryCrafting input) {
        return kind.craft(input.getWidth(), input.getHeight(), input::getStackInSlot, TextileItems.INSTANCE, ItemStack.EMPTY);
    }
}
