package com.nstut.firstworks.mixin;

import com.nstut.firstworks.ScriptWood;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.resources.ResourcePackType;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// The legacy KubeJS generator only enumerates its own block builders and on-disk files.
@Pseudo
@Mixin(targets = "dev.latvian.kubejs.script.data.KubeJSResourcePack", remap = false)
abstract class WoodPackIndex {
    @Inject(method = {"getResources", "func_225637_a_"}, at = @At("RETURN"), cancellable = true, require = 1)
    private void firstworks$list(ResourcePackType type, String namespace, String path, int depth,
            Predicate<String> filter, CallbackInfoReturnable<Collection<ResourceLocation>> info) {
        if (type != ResourcePackType.SERVER_DATA || !path.equals("recipes") && !path.equals("loot_tables")) return;
        Set<ResourceLocation> files = new LinkedHashSet<>(info.getReturnValue());
        ScriptWood.list(files, namespace, path, depth, filter);
        info.setReturnValue(files);
    }

    @Inject(method = {"getNamespaces", "func_195759_a"}, at = @At("RETURN"), cancellable = true, require = 1)
    private void firstworks$namespaces(ResourcePackType type, CallbackInfoReturnable<Set<String>> info) {
        Set<String> namespaces = new LinkedHashSet<>(info.getReturnValue());
        ScriptWood.namespaces(namespaces);
        info.setReturnValue(namespaces);
    }
}
