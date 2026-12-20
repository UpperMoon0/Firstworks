package com.nstut.firstworks;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class ViewerProbe implements IModPlugin {
    @Override public ResourceLocation getPluginUid() { return new ResourceLocation("firstworks:viewer_test"); }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        var manager = runtime.getRecipeManager();
        for (String station : ProcessDisplay.categories()) {
            var id = new ResourceLocation("firstworks:" + station);
            var type = manager.getRecipeType(id).orElseThrow();
            long count = manager.createRecipeLookup(type).get().count();
            System.out.println("Firstworks JEI " + station + " rows " + count);
            if (count <= 0) throw new IllegalStateException("No recipes for " + id);
        }
        ViewerSmoke.verified = true;
    }
}
