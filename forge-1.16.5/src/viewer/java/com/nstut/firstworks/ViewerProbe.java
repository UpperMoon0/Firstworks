package com.nstut.firstworks;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.util.ResourceLocation;

@JeiPlugin
public final class ViewerProbe implements IModPlugin {
    @Override public ResourceLocation getPluginUid() { return new ResourceLocation("firstworks", "viewer_test"); }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        for (String station : ProcessDisplay.categories()) {
            mezz.jei.api.recipe.IRecipeManager manager = runtime.getRecipeManager();
            int count = manager.getRecipes(manager.getRecipeCategory(new ResourceLocation("firstworks", station))).size();
            System.out.println("Firstworks JEI " + station + " rows " + count);
            if (count <= 0) throw new IllegalStateException("No recipes for " + station);
        }
        ViewerSmoke.verified = true;
    }
}
