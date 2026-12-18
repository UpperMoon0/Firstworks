package com.nstut.firstworks;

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

final class TextileRecipe extends CustomRecipe {
    private static final EnumMap<TextileCraft, Supplier<RecipeSerializer<TextileRecipe>>> TYPES =
            new EnumMap<>(TextileCraft.class);

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers =
                DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "firstworks");
        for (TextileCraft kind : TextileCraft.values()) {
            TYPES.put(kind, serializers.register(kind.id, () -> new SimpleCraftingRecipeSerializer<>(
                    (id, category) -> new TextileRecipe(id, category, kind))));
        }
        serializers.register(bus);
    }

    private TextileRecipe(ResourceLocation id, CraftingBookCategory category, TextileCraft kind) {
        super(id, category);
        this.kind = kind;
    }

    @Override public RecipeSerializer<TextileRecipe> getSerializer() { return TYPES.get(kind).get(); }

    private final TextileCraft kind;

    @Override public boolean canCraftInDimensions(int w, int h) { return kind.fits(w, h); }
    @Override public boolean matches(CraftingContainer input, Level level) { return !result(input).isEmpty(); }

    @Override public ItemStack assemble(CraftingContainer input, RegistryAccess registry) {
        return result(input);
    }

    private ItemStack result(CraftingContainer input) {
        return kind.craft(input.getWidth(), input.getHeight(), input::getItem, TextileItems.INSTANCE, ItemStack.EMPTY);
    }
}
