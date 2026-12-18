package com.nstut.firstworks;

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

final class TextileRecipe extends SpecialRecipe {
    private static final EnumMap<TextileCraft, Supplier<IRecipeSerializer<TextileRecipe>>> TYPES =
            new EnumMap<>(TextileCraft.class);

    static void register(IEventBus bus) {
        DeferredRegister<IRecipeSerializer<?>> serializers =
                DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "firstworks");
        for (TextileCraft kind : TextileCraft.values()) {
            TYPES.put(kind, serializers.register(kind.id, () -> new SpecialRecipeSerializer<>(id -> new TextileRecipe(id, kind))));
        }
        serializers.register(bus);
    }

    private TextileRecipe(ResourceLocation id, TextileCraft kind) { super(id); this.kind = kind; }

    @Override public IRecipeSerializer<TextileRecipe> getSerializer() { return TYPES.get(kind).get(); }

    private final TextileCraft kind;

    @Override public boolean canCraftInDimensions(int w, int h) { return kind.fits(w, h); }
    @Override public boolean matches(CraftingInventory input, World level) { return !result(input).isEmpty(); }

    @Override public ItemStack assemble(CraftingInventory input) {
        return result(input);
    }

    private ItemStack result(CraftingInventory input) {
        return kind.craft(input.getWidth(), input.getHeight(), input::getItem, TextileItems.INSTANCE, ItemStack.EMPTY);
    }
}
