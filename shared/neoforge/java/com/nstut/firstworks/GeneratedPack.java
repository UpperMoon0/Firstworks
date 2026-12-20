package com.nstut.firstworks;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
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
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.resource.EmptyPackResources;

final class GeneratedPack {
    static void add(AddPackFindersEvent event, String name, String label, Map<Identifier, byte[]> files) {
        PackType type = event.getPackType();
        var title = Component.literal(label);
        var location = new PackLocationInfo(name, title, PackSource.BUILT_IN, Optional.empty());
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
