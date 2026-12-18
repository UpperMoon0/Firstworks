package com.nstut.firstworks;

import net.minecraft.util.NonNullList;

import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipeSerializer;
import net.minecraft.item.crafting.SpecialRecipe;
import net.minecraft.item.crafting.SpecialRecipeSerializer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkshopRecipe extends SpecialRecipe {
    private static final EnumMap<WorkshopCraft, Supplier<IRecipeSerializer<WorkshopRecipe>>> TYPES =
            new EnumMap<>(WorkshopCraft.class);

    static void register(IEventBus bus) {
        DeferredRegister<IRecipeSerializer<?>> serializers =
                DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "firstworks");
        for (WorkshopCraft kind : WorkshopCraft.values()) {
            TYPES.put(kind, serializers.register(kind.id, () -> new SpecialRecipeSerializer<>(id -> new WorkshopRecipe(id, kind))));
        }
        serializers.register(bus);
    }

    private WorkshopRecipe(ResourceLocation id, WorkshopCraft kind) { super(id); this.kind = kind; }

    @Override public IRecipeSerializer<WorkshopRecipe> getSerializer() { return TYPES.get(kind).get(); }

    private final WorkshopCraft kind;

    @Override public boolean canCraftInDimensions(int w, int h) { return kind.fits(w, h); }
    @Override public boolean matches(CraftingInventory input, World level) { return !result(input).isEmpty(); }

    @Override public ItemStack assemble(CraftingInventory input) {
        return result(input);
    }

    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInventory input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.getContainerSize(), ItemStack.EMPTY);
        if (kind != WorkshopCraft.SCRAPE) return remaining;
        for (int slot = 0; slot < remaining.size(); slot++) {
            ItemStack held = input.getItem(slot);
            if (!WorkshopItems.INSTANCE.knife(held)) continue;
            ItemStack knife = held.copy();
            knife.setCount(1);
            if (knife.isDamageableItem()) {
                int next = knife.getDamageValue() + 1;
                if (next >= knife.getMaxDamage()) continue;
                knife.setDamageValue(next);
            }
            remaining.set(slot, knife);
        }
        return remaining;
    }

    private ItemStack result(CraftingInventory input) {
        return kind.craft(input.getWidth(), input.getHeight(), input::getItem, WorkshopItems.INSTANCE, ItemStack.EMPTY);
    }
}
