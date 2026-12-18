package com.nstut.firstworks;

import net.minecraft.core.NonNullList;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class WorkshopRecipe extends CustomRecipe {
    private static final EnumMap<WorkshopCraft, Supplier<RecipeSerializer<WorkshopRecipe>>> TYPES =
            new EnumMap<>(WorkshopCraft.class);

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers =
                DeferredRegister.create(Registries.RECIPE_SERIALIZER, "firstworks");
        for (WorkshopCraft kind : WorkshopCraft.values()) {
            // StreamCodec.unit checks equality with its constant when syncing a data pack.
            WorkshopRecipe recipe = new WorkshopRecipe(kind);
            TYPES.put(kind, serializers.register(kind.id, () -> new RecipeSerializer<>(
                    MapCodec.unit(recipe), StreamCodec.unit(recipe))));
        }
        serializers.register(bus);
    }

    private WorkshopRecipe(WorkshopCraft kind) { this.kind = kind; }

    @Override public RecipeSerializer<WorkshopRecipe> getSerializer() { return TYPES.get(kind).get(); }

    private final WorkshopCraft kind;

    @Override public boolean matches(CraftingInput input, Level level) { return !result(input).isEmpty(); }

    @Override public ItemStack assemble(CraftingInput input) {
        return result(input);
    }

    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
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

    private ItemStack result(CraftingInput input) {
        return kind.craft(input.width(), input.height(), input::getItem, WorkshopItems.INSTANCE, ItemStack.EMPTY);
    }
}
