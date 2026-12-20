package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.InclusiveRange;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.resource.EmptyPackResources;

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
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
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
        var title = Component.literal("Firstworks wood families");
        var location = new PackLocationInfo("firstworks/wood_families", title, PackSource.BUILT_IN, Optional.empty());
        var meta = new PackMetadataSection(title, new InclusiveRange<>(SharedConstants.getCurrentVersion().packVersion(type)));
        var supplier = new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo info) {
                return new EmptyPackResources(info, meta) {
                    @Override public Set<String> getNamespaces(PackType requested) {
                        if (type != requested) return Set.of();
                        Set<String> result = new HashSet<>();
                        files.keySet().forEach(id -> result.add(id.getNamespace()));
                        return result;
                    }

                    @Override public IoSupplier<InputStream> getResource(PackType requested, Identifier id) {
                        byte[] bytes = files.get(id);
                        return requested != type || bytes == null ? null : () -> new ByteArrayInputStream(bytes);
                    }

                    @Override public void listResources(PackType requested, String ns, String folder, ResourceOutput output) {
                        if (requested != type) return;
                        files.forEach((id, bytes) -> {
                            if (id.getNamespace().equals(ns) && (folder.isEmpty() || id.getPath().startsWith(folder + "/")))
                                output.accept(id, () -> new ByteArrayInputStream(bytes));
                        });
                    }
                };
            }

            @Override public PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) { return openPrimary(info); }
        };
        event.addRepositorySource(consumer -> consumer.accept(Objects.requireNonNull(Pack.readMetaAndCreate(
                location, supplier, type, new PackSelectionConfig(true, Pack.Position.BOTTOM, false)))));
    }
}
