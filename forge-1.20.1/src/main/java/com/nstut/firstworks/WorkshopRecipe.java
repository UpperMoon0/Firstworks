package com.nstut.firstworks;

import net.minecraft.core.NonNullList;

import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkshopRecipe extends CustomRecipe {
    private static final EnumMap<WorkshopCraft, Supplier<RecipeSerializer<WorkshopRecipe>>> TYPES =
            new EnumMap<>(WorkshopCraft.class);

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers =
                DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "firstworks");
        for (WorkshopCraft kind : WorkshopCraft.values()) {
            TYPES.put(kind, serializers.register(kind.id, () -> new SimpleCraftingRecipeSerializer<>(
                    (id, category) -> new WorkshopRecipe(id, category, kind))));
        }
        serializers.register(bus);
    }

    private WorkshopRecipe(ResourceLocation id, CraftingBookCategory category, WorkshopCraft kind) {
        super(id, category);
        this.kind = kind;
    }

    @Override public RecipeSerializer<WorkshopRecipe> getSerializer() { return TYPES.get(kind).get(); }

    private final WorkshopCraft kind;

    @Override public boolean canCraftInDimensions(int w, int h) { return kind.fits(w, h); }
    @Override public boolean matches(CraftingContainer input, Level level) { return !result(input).isEmpty(); }

    @Override public ItemStack assemble(CraftingContainer input, RegistryAccess registry) {
        return result(input);
    }

    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer input) {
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

    private ItemStack result(CraftingContainer input) {
        return kind.craft(input.getWidth(), input.getHeight(), input::getItem, WorkshopItems.INSTANCE, ItemStack.EMPTY);
    }
}
