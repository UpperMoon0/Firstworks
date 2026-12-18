package com.nstut.firstworks;

import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;

final class RecipeProgression {
    static void register() {
        NeoForge.EVENT_BUS.addListener(RecipeProgression::rewrite);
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
