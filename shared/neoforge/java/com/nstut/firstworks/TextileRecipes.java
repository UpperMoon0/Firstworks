package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

@EventBusSubscriber(modid = "firstworks")
final class TextileRecipes {
    // JEI may be installed only on the client. It needs the actual server recipe IDs.
    @SubscribeEvent public static void sync(OnDatapackSyncEvent event) {
        event.sendRecipes(RecipeType.CRAFTING);
    }

    @EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
    static final class Client {
        static List<TextileDisplay> active = List.of();

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void received(RecipesReceivedEvent event) {
            active = TextileDisplay.active(id -> event.getRecipeMap().byKey(key(id)) != null);
        }

        @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
            active = List.of();
        }
    }

    private static ResourceKey<Recipe<?>> key(String id) {
        return ResourceKey.create(Registries.RECIPE, Identifier.parse(id));
    }

    static List<RecipeHolder<CraftingRecipe>> displays() {
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        WorkshopItems items = WorkshopItems.INSTANCE;
        for (TextileDisplay display : Client.active) {
            Ingredient fleece = DataComponentIngredient.of(true, items.fleece(WorkshopCraft.CLEAN, 1, display.color));
            var ingredients = display.bed ? Map.of('C', Ingredient.of(items.create(WorkshopCraft.CLOTH).getItem()),
                    'W', fleece, 'P', Ingredient.of(BuiltInRegistries.ITEM.getOrThrow(ItemTags.PLANKS)))
                    : Map.of('W', fleece);
            var category = display.bed ? CraftingBookCategory.MISC : CraftingBookCategory.BUILDING;
            var recipe = new ShapedRecipe(new Recipe.CommonInfo(true), new CraftingRecipe.CraftingBookInfo(category, ""),
                    ShapedRecipePattern.of(ingredients, display.pattern()),
                    ItemStackTemplate.fromNonEmptyStack(items.vanilla(display.bed, display.color)));
            recipes.add(new RecipeHolder<>(key(display.id(DyeColor.byId(display.color).getName())), recipe));
        }
        return recipes;
    }
}
