package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.item.DyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipe;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.crafting.NBTIngredient;

final class TextileRecipes {
    static List<ShapedRecipe> displays() {
        List<ShapedRecipe> recipes = new ArrayList<>();
        if (Minecraft.getInstance().level == null) return recipes;
        Ingredient cloth = Ingredient.of(WorkshopItems.INSTANCE.create(WorkshopCraft.CLOTH));
        Ingredient planks = Ingredient.of(ItemTags.PLANKS);
        for (TextileDisplay display : TextileDisplay.active(id -> Minecraft.getInstance().level.getRecipeManager()
                .byKey(new ResourceLocation(id)).isPresent())) {
            ItemStack clean = WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, 1, display.color);
            NonNullList<Ingredient> grid = NonNullList.create();
            display.fill(grid, cloth, new NBTIngredient(clean) {}, planks);
            ItemStack output = WorkshopItems.INSTANCE.vanilla(display.bed, display.color);
            ResourceLocation id = new ResourceLocation(display.id(DyeColor.byId(display.color).getName()));
            recipes.add(new ShapedRecipe(id, "", display.width(), display.width(), grid, output));
        }
        return recipes;
    }
}
