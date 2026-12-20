package com.nstut.firstworks;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.IJeiRuntime;

@JEIPlugin
public final class ViewerProbe implements IModPlugin {

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        for (String station : ProcessDisplay.categories()) {
            mezz.jei.api.IRecipeRegistry manager = runtime.getRecipeRegistry();
            int count = manager.getRecipeWrappers(manager.getRecipeCategory("firstworks:" + station)).size();
            System.out.println("Firstworks JEI " + station + " rows " + count);
            if (count <= 0) throw new IllegalStateException("No recipes for " + station);
        }
        if (!ViewerSmoke.verified) net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(ViewerSmoke.class);
        ViewerSmoke.verified = true;
    }
}
