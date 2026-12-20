package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.Pack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Startup registration for packs that do not use KubeJS. */
final class ConfiguredWoods {
    private final Map<Identifier, byte[]> assets = new LinkedHashMap<>();
    private final Map<Identifier, byte[]> data = new LinkedHashMap<>();
    private final Map<String, JsonObject> languages = new HashMap<>();
    private final JsonArray axe = new JsonArray();

    static void register(IEventBus bus) {
        var file = FMLPaths.CONFIGDIR.get().resolve("firstworks/wood_families.json");
        if (!Files.isRegularFile(file)) return;
        try (var reader = Files.newBufferedReader(file)) {
            ConfiguredWoods woods = new ConfiguredWoods();
            var gson = new Gson();
            var families = JsonParser.parseReader(reader).getAsJsonObject();
            for (var entry : families.entrySet()) {
                var key = Identifier.parse(entry.getKey());
                if (!entry.getKey().contains(":") || key.getNamespace().equals("minecraft"))
                    throw new IllegalArgumentException("Use a pack namespace for " + key);
                var family = new WoodFamily(key.toString(), gson.fromJson(entry.getValue(), Map.class));
                woods.add(bus, key, family);
            }
            if (woods.assets.isEmpty()) return;
            woods.languages.forEach((ns, json) -> put(woods.assets, ns, "lang/en_us", json));
            JsonObject tag = new JsonObject();
            tag.add("values", woods.axe);
            put(woods.data, "minecraft", "tags/block/mineable/axe", tag);
            WoodFamily.tags(families.keySet(), true, (path, json) -> put(woods.data, "firstworks", path, json));
            bus.addListener(woods::packs);
        } catch (IOException error) {
            throw new UncheckedIOException("Could not load " + file, error);
        }
    }

    private static void put(Map<Identifier, byte[]> files, String ns, String path, JsonObject json) {
        files.put(Identifier.fromNamespaceAndPath(ns, path + ".json"), json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void add(IEventBus bus, Identifier key, WoodFamily family) {
        String ns = key.getNamespace();
        var blocks = DeferredRegister.createBlocks(ns);
        var items = DeferredRegister.createItems(ns);
        family.register();
        for (boolean loom : new boolean[]{true, false}) {
            String name = key.getPath() + (loom ? "_loom" : "_barrel");
            String id = ns + ":" + name;
            var holder = blocks.registerBlock(name, props -> {
                var block = loom ? new WeavingLoom(props) : new WorkshopBarrel(props);
                (loom ? WeavingLoom.scripted : WorkshopBarrel.scripted).add(block);
                return block;
            });
            items.registerSimpleBlockItem(name, holder);
            axe.add(id);
            family.assets(id, loom, true, (path, json) -> put(assets, ns, path, json));
            languages.computeIfAbsent(ns, ignored -> new JsonObject()).addProperty(
                    "block." + ns + "." + name.replace('/', '.'), family.label + (loom ? " Loom" : " Barrel"));
            if (family.recipes) put(data, ns, "recipe/" + name, family.recipe(id, loom, true));
            put(data, ns, "loot_table/blocks/" + name, family.loot(id));
        }
        blocks.register(bus);
        items.register(bus);
    }

    private void packs(AddPackFindersEvent event) {
        PackType type = event.getPackType();
        var files = type == PackType.CLIENT_RESOURCES ? assets : data;
        GeneratedPack.add(event, "firstworks/wood_families", "Firstworks wood families", files);
    }
}
