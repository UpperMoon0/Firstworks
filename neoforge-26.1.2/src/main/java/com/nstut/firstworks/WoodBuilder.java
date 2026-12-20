package com.nstut.firstworks;

import dev.latvian.mods.kubejs.block.BlockBuilder;
import dev.latvian.mods.kubejs.generator.KubeDataGenerator;
import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import java.util.Map;

public final class WoodBuilder extends BlockBuilder {
    private final boolean loom;
    private WoodFamily family;

    WoodBuilder(Identifier id, boolean loom) {
        super(id);
        this.loom = loom;
        Identifier group = Identifier.fromNamespaceAndPath("firstworks", loom ? "looms" : "barrels");
        tagBlock(new Identifier[]{net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE.location(), group});
        tagItem(new Identifier[]{group});
    }

    public static void registerWoodType(dev.latvian.mods.rhino.Context context,
            dev.latvian.mods.kubejs.registry.RegistryKubeEvent<Block> event,
            String name, Map<?, ?> properties) {
        WoodFamily family = new WoodFamily(name, properties);
        family.register();
        for (String kind : new String[]{"loom", "barrel"}) {
            WoodBuilder builder = (WoodBuilder) event.create(context,
                    new dev.latvian.mods.kubejs.util.KubeIdentifier(Identifier.parse(family.id + "_" + kind)),
                    new dev.latvian.mods.kubejs.util.KubeIdentifier(Identifier.parse("firstworks:" + kind)));
            builder.family = family;
            builder.displayName(Component.literal(family.label + (builder.loom ? " Loom" : " Barrel")));
        }
    }

    @Override public Block createObject() {
        Block block = loom ? new WeavingLoom(createProperties()) : new WorkshopBarrel(createProperties());
        (loom ? WeavingLoom.scripted : WorkshopBarrel.scripted).add(block);
        return block;
    }

    @Override public void generateData(KubeDataGenerator generator) {
        super.generateData(generator);
        if (family != null && family.recipes)
            generator.json(id.withPath("recipe/" + id.getPath()), family.recipe(id.toString(), loom, true));
    }

    @Override public void generateAssets(KubeAssetGenerator generator) {
        if (family == null) {
            super.generateAssets(generator);
            return;
        }
        family.assets(id.toString(), loom, true, (path, json) -> generator.json(id.withPath(path), json));
    }
}
