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
            AnimalProfiles profiles = new AnimalProfiles();
            resources.listResources(AnimalProfiles.PATH, path -> path.endsWith(".json")).stream().sorted()
                    .forEach(id -> profiles.read(id.toString(), () -> new java.io.InputStreamReader(
                            resources.getResource(id).getInputStream(), java.nio.charset.StandardCharsets.UTF_8)));
            AnimalProfiles.active = profiles;
            CoolingProfiles cooling = new CoolingProfiles();
            resources.listResources(CoolingProfiles.PATH, path -> path.endsWith(".json")).stream().sorted()
                    .forEach(id -> cooling.read(id.toString(), () -> new java.io.InputStreamReader(
                            resources.getResource(id).getInputStream(), java.nio.charset.StandardCharsets.UTF_8)));
            CoolingProfiles.active = cooling;
            List<IRecipe<?>> result = new ArrayList<>();
            for (IRecipe<?> recipe : manager.getRecipes()) {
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
                        new JsonParser().parse(replacement).getAsJsonObject()));
            }
            manager.replaceRecipes(result);
        });
    }
}
