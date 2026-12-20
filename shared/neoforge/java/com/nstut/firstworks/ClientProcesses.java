package com.nstut.firstworks;

import java.util.List;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
final class ClientProcesses {
    static List<ProcessRecipe> recipes = List.of();

    @SubscribeEvent public static void received(RecipesReceivedEvent event) {
        java.util.Map<String, ProcessRecipe> ordered = new java.util.TreeMap<>();
        for (var holder : event.getRecipeMap().values()) {
            if (holder.value() instanceof ProcessRecipe recipe) {
                String id = holder.id().identifier().toString();
                recipe.spec.identify(id);
                ordered.put(id, recipe);
            }
        }
        recipes = List.copyOf(ordered.values());
    }

    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        recipes = List.of();
    }
}
