package com.nstut.firstworks.mixin;

import com.google.gson.JsonElement;
import com.nstut.firstworks.ScriptWood;
import java.util.Map;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.latvian.kubejs.server.KubeJSServerResourcePack", remap = false)
abstract class ServerWoodPack {
    @Inject(method = "generateJsonFiles", at = @At("RETURN"), require = 1)
    private void firstworks$wood(Map<ResourceLocation, JsonElement> files, CallbackInfo info) {
        ScriptWood.generate(files, false);
    }
}
