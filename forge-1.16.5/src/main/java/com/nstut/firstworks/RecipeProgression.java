package com.nstut.firstworks;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ResourceLocation;
import net.minecraft.resources.IResourceManagerReloadListener;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.RecipeManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;

final class RecipeProgression {
    static void register() {
        MinecraftForge.EVENT_BUS.addListener(RecipeProgression::onReload);
    }

    private static void onReload(AddReloadListenerEvent event) {
        RecipeManager manager = event.getDataPackRegistries().getRecipeManager();
        event.addListener((IResourceManagerReloadListener) resources -> {
            List<IRecipe<?>> result = new ArrayList<>();
            for (IRecipe<?> recipe : manager.getRecipes()) {
                ResourceLocation id = recipe.getId();
                if (!id.getNamespace().equals("minecraft")) {
                    result.add(recipe);
                    continue;
                }
                if (Progression.REMOVE.contains(id.getPath())) continue;
                String replacement = Progression.REPLACE.get(id.getPath());
                result.add(replacement == null ? recipe : RecipeManager.fromJson(id,
                        new JsonParser().parse(replacement).getAsJsonObject()));
            }
            manager.replaceRecipes(result);
        });
    }
}
