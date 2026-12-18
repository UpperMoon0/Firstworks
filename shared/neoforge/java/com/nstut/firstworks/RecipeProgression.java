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
        for (String name : Progression.REMOVE) recipes.remove(Identifier.parse("minecraft:" + name));
        Progression.REPLACE.forEach((name, json) ->
                recipes.computeIfPresent(Identifier.parse("minecraft:" + name), (id, previous) -> JsonParser.parseString(json)));
    }
}
