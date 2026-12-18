package com.nstut.firstworks;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import java.util.HashMap;
import java.util.Map;

public final class ScriptPlugin implements KubeJSPlugin {
    static final Map<String, EventHandler> HANDLERS = new HashMap<>();

    @Override public void registerEvents(EventGroupRegistry registry) {
        EventGroup group = EventGroup.of("FirstworksEvents");
        for (String action : new String[]{"barrelProcess", "loomWeaving", "spindleSpinning",
                "brickMolding", "mortarGrinding", "quernGrinding", "workshopProcessing"}) {
            HANDLERS.put(action + "Starting", group.server(action + "Starting", () -> WorkshopScriptEvent.class).hasResult());
            HANDLERS.put(action + "Completed", group.server(action + "Completed", () -> WorkshopScriptEvent.class));
        }
        registry.register(group);
    }
}
