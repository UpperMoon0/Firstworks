package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.common.crafting.StrictNBTIngredient;

final class TextileRecipes {
    static List<CraftingRecipe> displays() {
        List<CraftingRecipe> recipes = new ArrayList<>();
        if (Minecraft.getInstance().level == null) return recipes;
        Ingredient cloth = Ingredient.of(WorkshopItems.INSTANCE.create(WorkshopCraft.CLOTH));
        Ingredient planks = Ingredient.of(ItemTags.PLANKS);
        for (TextileDisplay display : TextileDisplay.active(id -> Minecraft.getInstance().level.getRecipeManager()
                .byKey(new ResourceLocation(id)).isPresent())) {
            ItemStack clean = WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, 1, display.color);
            NonNullList<Ingredient> grid = NonNullList.create();
            display.fill(grid, cloth, StrictNBTIngredient.of(clean), planks);
            ItemStack output = WorkshopItems.INSTANCE.vanilla(display.bed, display.color);
            ResourceLocation id = new ResourceLocation(display.id(DyeColor.byId(display.color).getName()));
            recipes.add(new ShapedRecipe(id, "",
                    display.bed ? CraftingBookCategory.MISC : CraftingBookCategory.BUILDING,
                    display.width(), display.width(), grid, output));
        }
        return recipes;
    }
}
