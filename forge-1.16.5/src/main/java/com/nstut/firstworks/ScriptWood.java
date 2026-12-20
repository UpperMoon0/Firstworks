package com.nstut.firstworks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.eventbus.api.IEventBus;

public final class ScriptWood {
    private static final Map<String, WoodFamily> families = new LinkedHashMap<>();
    private static final Map<String, Block> blocks = new LinkedHashMap<>();

    static void add(WoodFamily family) {
        if (families.putIfAbsent(family.id, family) != null) throw new IllegalArgumentException(family.id);
        family.register();
    }

    static void register(IEventBus bus) {
        bus.addGenericListener(Block.class, ScriptWood::blocks);
        bus.addGenericListener(Item.class, ScriptWood::items);
    }

    private static void blocks(RegistryEvent.Register<Block> event) {
        for (WoodFamily family : families.values()) {
            for (boolean loom : new boolean[]{true, false}) {
                String id = family.id + (loom ? "_loom" : "_barrel");
                Block block = loom ? new WeavingLoom(Block.Properties.of(Material.WOOD))
                        : new WorkshopBarrel(Block.Properties.of(Material.WOOD));
                event.getRegistry().register(block.setRegistryName(new ResourceLocation(id)));
                blocks.put(id, block);
                (loom ? WeavingLoom.scripted : WorkshopBarrel.scripted).add(block);
            }
        }
    }

    private static void items(RegistryEvent.Register<Item> event) {
        blocks.forEach((id, block) -> event.getRegistry().register(
                new BlockItem(block, CreativeGroup.properties()).setRegistryName(new ResourceLocation(id))));
    }

    public static void namespaces(java.util.Set<String> namespaces) {
        if (!families.isEmpty()) namespaces.add("firstworks");
        for (String id : families.keySet()) namespaces.add(new ResourceLocation(id).getNamespace());
    }

    public static void list(java.util.Collection<ResourceLocation> files, String namespace, String folder,
                            int depth, java.util.function.Predicate<String> filter) {
        for (String id : blocks.keySet()) {
            ResourceLocation block = new ResourceLocation(id);
            if (!block.getNamespace().equals(namespace)) continue;
            String path = block.getPath();
            if (folder.equals("loot_tables")) path = "blocks/" + path;
            else if (!folder.equals("recipes") || !families.get(id.substring(0, id.lastIndexOf('_'))).recipes) continue;
            if (path.split("/").length > depth || !filter.test(path.substring(path.lastIndexOf('/') + 1) + ".json")) continue;
            files.add(new ResourceLocation(namespace, folder + "/" + path + ".json"));
        }
    }

    public static void generate(Map<ResourceLocation, JsonElement> files, boolean client) {
        JsonObject names = new JsonObject();
        for (WoodFamily family : families.values()) {
            for (boolean loom : new boolean[]{true, false}) {
                String id = family.id + (loom ? "_loom" : "_barrel");
                ResourceLocation key = new ResourceLocation(id);
                String namespace = key.getNamespace();
                if (client) {
                    family.assets(id, loom, false, (path, json) -> files.put(new ResourceLocation(namespace, path), json));
                    names.addProperty("block." + namespace + "." + key.getPath().replace('/', '.'),
                            family.label + (loom ? " Loom" : " Barrel"));
                } else {
                    if (family.recipes) files.put(new ResourceLocation(namespace, "recipes/" + key.getPath()),
                            family.recipe(id, loom, false));
                    files.put(new ResourceLocation(namespace, "loot_tables/blocks/" + key.getPath()),
                            family.loot(id));
                }
            }
        }
        // These paths also exist in the base pack. The tag loader merges all providers.
        if (!client) WoodFamily.tags(families.keySet(), false, (path, tag) -> {
            ResourceLocation key = new ResourceLocation("firstworks", path);
            if (files.containsKey(key)) {
                JsonObject previous = files.get(key).getAsJsonObject();
                previous.getAsJsonArray("values").addAll(tag.getAsJsonArray("values"));
            } else files.put(key, tag);
        });
        if (client && !families.isEmpty()) {
            ResourceLocation language = new ResourceLocation("kubejs:lang/en_us");
            JsonObject merged = files.containsKey(language) ? files.get(language).getAsJsonObject() : new JsonObject();
            names.entrySet().forEach(entry -> merged.add(entry.getKey(), entry.getValue()));
            files.put(language, merged);
        }
    }

    private ScriptWood() {}
}
