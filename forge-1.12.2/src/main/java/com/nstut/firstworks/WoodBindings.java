package com.nstut.firstworks;

import dev.latvian.kubejs.block.BlockRegistryEventJS;
import dev.latvian.kubejs.script.BindingsEvent;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class WoodBindings {
    @SubscribeEvent public void bind(BindingsEvent event) {
        event.add("Firstworks", this);
    }

    public void registerWoodType(BlockRegistryEventJS event, String id, Map<?, ?> values) {
        WoodFamily family = new WoodFamily(id, values);
        ScriptWood.metadata(family, values);
        for (boolean loom : new boolean[]{true, false}) {
            ResourceLocation key = new ResourceLocation(family.id + (loom ? "_loom" : "_barrel"));
            Block block = loom ? new WeavingLoom(key) : new WorkshopBarrel(key);
            event.registry.register(block);
            ScriptWood.blocks.put(key, family);
        }
    }
}
