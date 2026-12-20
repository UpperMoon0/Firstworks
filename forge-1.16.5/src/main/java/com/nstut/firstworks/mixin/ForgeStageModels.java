package com.nstut.firstworks.mixin;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Discover stage files during each bake, after packs have joined the resource manager. */
@Mixin(value = ModelLoader.class, remap = false)
abstract class ForgeStageModels {
    @Inject(method = "getSpecialModels", at = @At("RETURN"), cancellable = true)
    private void firstworks$stages(CallbackInfoReturnable<Set<ResourceLocation>> result) {
        Set<ResourceLocation> models = new HashSet<>(result.getReturnValue());
        for (ResourceLocation file : Minecraft.getInstance().getResourceManager()
                .listResources("models/forge_workpieces", name -> name.endsWith(".json"))) {
            String path = file.getPath();
            models.add(new ResourceLocation(file.getNamespace(), path.substring("models/".length(), path.length() - 5)));
        }
        if (Boolean.getBoolean("firstworks.testViewer"))
            System.out.println("Firstworks stage scan " + (models.size() - result.getReturnValue().size()));
        result.setReturnValue(models);
    }
}
