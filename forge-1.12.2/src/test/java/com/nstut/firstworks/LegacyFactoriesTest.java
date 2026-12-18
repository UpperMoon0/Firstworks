package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IRecipeFactory;
import net.minecraftforge.common.crafting.JsonContext;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyFactoriesTest {
    private JsonObject read(String path) throws IOException {
        try (Reader input = new InputStreamReader(getClass().getResourceAsStream(
                "/assets/firstworks/recipes/" + path + ".json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(input, JsonObject.class);
        }
    }

    @Test public void disabledVanillaIdsCannotProduceItemsOrAppearInRecipeBook() {
        Bootstrap.register();
        WorkshopRecipe.DisabledRoute recipe = new WorkshopRecipe.DisabledRoute();
        assertFalse(recipe.canFit(3, 3));
        assertFalse(recipe.matches(null, null));
        assertTrue(recipe.getRecipeOutput().isEmpty());
        assertTrue(recipe.getCraftingResult(null).isEmpty());
        assertTrue(recipe.isDynamic());
    }

    @Test public void forgeParsesEverySpecialCraftUsingPackagedFactories() throws Exception {
        Bootstrap.register();
        JsonObject factories = read("_factories").getAsJsonObject("recipes");
        for (WorkshopCraft kind : WorkshopCraft.values()) {
            IRecipeFactory factory = (IRecipeFactory) Class.forName(factories.get(kind.id).getAsString())
                    .getDeclaredConstructor().newInstance();
            CraftingHelper.register(new ResourceLocation("firstworks", kind.id), factory);
            net.minecraft.item.crafting.IRecipe recipe = CraftingHelper.getRecipe(
                    read(kind.recipeId()), new JsonContext("firstworks"));
            assertTrue(recipe instanceof WorkshopRecipe);
            assertTrue(recipe.isDynamic());
            assertEquals(kind.fits(2, 2), recipe.canFit(2, 2));
        }
    }
}
