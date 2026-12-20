package com.nstut.firstworks;

import dev.latvian.kubejs.KubeJSPlugin;
import dev.latvian.kubejs.block.BlockRegistryEventJS;
import dev.latvian.kubejs.script.BindingsEvent;
import dev.latvian.kubejs.script.ScriptType;
import java.util.Map;

public final class ScriptPlugin extends KubeJSPlugin {
    @Override public void addBindings(BindingsEvent bindings) {
        if (bindings.type == ScriptType.STARTUP) bindings.add("Firstworks", new ScriptPlugin());
    }

    public void registerWoodType(BlockRegistryEventJS event, String name, Map<?, ?> properties) {
        WoodFamily family = new WoodFamily(name, properties);
        ScriptWood.add(family);
    }
}
