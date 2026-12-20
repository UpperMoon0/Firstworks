package com.nstut.firstworks;

import dev.latvian.mods.kubejs.block.BlockBuilder;
import dev.latvian.mods.kubejs.generator.DataJsonGenerator;
import dev.latvian.mods.kubejs.generator.AssetJsonGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import java.util.Map;

public final class WoodBuilder extends BlockBuilder {
    private final boolean loom;
    private WoodFamily family;

    WoodBuilder(ResourceLocation id, boolean loom) {
        super(id);
        this.loom = loom;
        tagBlock(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE.location());
        ResourceLocation group = new ResourceLocation("firstworks", loom ? "looms" : "barrels");
        tagBlock(group);
        tagItem(group);
    }

    public static void registerWoodType(dev.latvian.mods.kubejs.registry.RegistryEventJS<Block> event,
            String name, Map<?, ?> properties) {
        WoodFamily family = new WoodFamily(name, properties);
        family.register();
        for (String kind : new String[]{"loom", "barrel"}) {
            WoodBuilder builder = (WoodBuilder) event.create(family.id + "_" + kind, "firstworks:" + kind);
            builder.family = family;
            builder.displayName(Component.literal(family.label + (builder.loom ? " Loom" : " Barrel")));
        }
    }

    @Override public Block createObject() {
        Block block = loom ? new WeavingLoom(createProperties()) : new WorkshopBarrel(createProperties());
        (loom ? WeavingLoom.scripted : WorkshopBarrel.scripted).add(block);
        return block;
    }

    @Override public void generateDataJsons(DataJsonGenerator generator) {
        super.generateDataJsons(generator);
        if (family != null && family.recipes)
            generator.json(id.withPath("recipes/" + id.getPath()), family.recipe(id.toString(), loom, false));
    }

    @Override public void generateAssetJsons(AssetJsonGenerator generator) {
        if (family == null) {
            super.generateAssetJsons(generator);
            return;
        }
        family.assets(id.toString(), loom, false, (path, json) -> generator.json(id.withPath(path), json));
    }
}
