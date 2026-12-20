package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockPlanks;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.crafting.IngredientNBT;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class TextileRecipes {
    static List<ShapedRecipes> displays() {
        List<ShapedRecipes> recipes = new ArrayList<>();
        Ingredient cloth = Ingredient.fromStacks(WorkshopItems.INSTANCE.create(WorkshopCraft.CLOTH));
        ItemStack[] boards = java.util.Arrays.stream(BlockPlanks.EnumType.values())
                .map(type -> new ItemStack(Blocks.PLANKS, 1, type.getMetadata())).toArray(ItemStack[]::new);
        Ingredient planks = Ingredient.fromStacks(boards);
        for (TextileDisplay display : TextileDisplay.active(id -> ForgeRegistries.RECIPES.containsKey(new ResourceLocation(id)))) {
            ItemStack clean = WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, 1, display.color);
            NonNullList<Ingredient> grid = NonNullList.create();
            display.fill(grid, cloth, new IngredientNBT(clean) {}, planks);
            ItemStack output = WorkshopItems.INSTANCE.vanilla(display.bed, display.color);
            ShapedRecipes recipe = new ShapedRecipes("", display.width(), display.width(), grid, output);
            recipe.setRegistryName(new ResourceLocation(display.id(EnumDyeColor.byMetadata(display.color).getName())));
            recipes.add(recipe);
        }
        return recipes;
    }
}
