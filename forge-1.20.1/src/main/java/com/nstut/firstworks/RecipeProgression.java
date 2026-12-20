package com.nstut.firstworks;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;

final class RecipeProgression {
    static void register() {
        MinecraftForge.EVENT_BUS.addListener(RecipeProgression::onReload);
    }

    private static void onReload(AddReloadListenerEvent event) {
        RecipeManager manager = event.getServerResources().getRecipeManager();
        event.addListener((ResourceManagerReloadListener) resources -> {
            AnimalProfiles profiles = new AnimalProfiles();
            resources.listResources(AnimalProfiles.PATH, id -> id.getPath().endsWith(".json"))
                    .entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                    .forEach(entry -> profiles.read(entry.getKey().toString(), entry.getValue()::openAsReader));
            AnimalProfiles.active = profiles;
            CoolingProfiles cooling = new CoolingProfiles();
            resources.listResources(CoolingProfiles.PATH, id -> id.getPath().endsWith(".json"))
                    .entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                    .forEach(entry -> cooling.read(entry.getKey().toString(), entry.getValue()::openAsReader));
            CoolingProfiles.active = cooling;
            List<Recipe<?>> result = new ArrayList<>();
            for (Recipe<?> recipe : manager.getRecipes()) {
                ResourceLocation id = recipe.getId();
                PortSettings settings = PortSettings.active;
                if (id.getNamespace().equals("firstworks") && settings.disabledRecipe(id.getPath())) continue;
                if (!id.getNamespace().equals("minecraft") || !settings.changeVanilla(id.getPath())) {
                    result.add(recipe);
                    continue;
                }
                if (Progression.REMOVE.contains(id.getPath())) continue;
                String replacement = Progression.REPLACE.get(id.getPath());
                result.add(replacement == null ? recipe : RecipeManager.fromJson(id,
                        JsonParser.parseString(replacement).getAsJsonObject(), event.getConditionContext()));
            }
            manager.replaceRecipes(result);
        });
    }
}
