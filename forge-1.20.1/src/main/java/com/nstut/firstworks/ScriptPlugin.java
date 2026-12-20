package com.nstut.firstworks;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.KubeJSPlugin;
import java.util.HashMap;
import java.util.Map;

public final class ScriptPlugin extends KubeJSPlugin {
    static final Map<String, EventHandler> HANDLERS = new HashMap<>();

    @Override public void init() {
        dev.latvian.mods.kubejs.registry.RegistryInfo.BLOCK.addType("firstworks:loom", WoodBuilder.class, id -> new WoodBuilder(id, true));
        dev.latvian.mods.kubejs.registry.RegistryInfo.BLOCK.addType("firstworks:barrel", WoodBuilder.class, id -> new WoodBuilder(id, false));
    }

    @Override public void registerBindings(dev.latvian.mods.kubejs.script.BindingsEvent bindings) {
        if (bindings.getType().isStartup()) bindings.add("Firstworks", WoodBuilder.class);
    }

    @Override public void registerEvents() {
        EventGroup group = EventGroup.of("FirstworksEvents");
        for (String action : new String[]{"barrelProcess", "loomWeaving", "spindleSpinning",
                "brickMolding", "mortarGrinding", "quernGrinding", "workshopProcessing"}) {
            HANDLERS.put(action + "Starting", group.server(action + "Starting", () -> WorkshopScriptEvent.class).hasResult());
            HANDLERS.put(action + "Completed", group.server(action + "Completed", () -> WorkshopScriptEvent.class));
        }
        group.register();
    }
}
