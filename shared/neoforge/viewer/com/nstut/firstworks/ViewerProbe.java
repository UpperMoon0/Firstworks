package com.nstut.firstworks;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class ViewerProbe implements IModPlugin {
    @Override public Identifier getPluginUid() { return Identifier.parse("firstworks:viewer_test"); }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        var manager = runtime.getRecipeManager();
        for (String station : ProcessDisplay.categories()) {
            var id = Identifier.parse("firstworks:" + station);
            var type = manager.getRecipeType(id).orElseThrow();
            long count = manager.createRecipeLookup(type).get().count();
            System.out.println("Firstworks JEI " + station + " rows " + count);
            if (count <= 0) throw new IllegalStateException("No recipes for " + id);
        }
        ViewerSmoke.verified = true;
    }
}
