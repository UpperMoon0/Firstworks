package com.nstut.firstworks;

import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;

final class RecipeProgression {
    static void register() {
        NeoForge.EVENT_BUS.addListener(RecipeProgression::rewrite);
        NeoForge.EVENT_BUS.addListener(RecipeProgression::profiles);
    }

    private static void profiles(net.neoforged.neoforge.event.AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("firstworks:animal_materials"),
                (net.minecraft.server.packs.resources.ResourceManagerReloadListener) resources -> {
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
                });
    }

    private static void rewrite(ModifyRecipeJsonsEvent event) {
        var recipes = event.getRecipeJsons();
        PortSettings settings = PortSettings.active;
        recipes.keySet().removeIf(id -> id.getNamespace().equals("firstworks") && settings.disabledRecipe(id.getPath()));
        for (String name : Progression.REMOVE)
            if (settings.changeVanilla(name)) recipes.remove(Identifier.parse("minecraft:" + name));
        Progression.REPLACE.forEach((name, json) -> {
            if (settings.changeVanilla(name))
                recipes.computeIfPresent(Identifier.parse("minecraft:" + name), (id, previous) -> JsonParser.parseString(json));
        });
    }
}
