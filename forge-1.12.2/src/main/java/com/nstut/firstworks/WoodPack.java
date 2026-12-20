package com.nstut.firstworks;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.MetadataSerializer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "firstworks", value = Side.CLIENT)
public final class WoodPack implements IResourcePack {
    private final Map<ResourceLocation, byte[]> resources = new HashMap<>();
    private final Set<String> domains = new HashSet<>();

    @SubscribeEvent public static void install(net.minecraftforge.event.RegistryEvent.Register<net.minecraft.item.Item> event) {
        if (ScriptWood.blocks.isEmpty()) return;
        // KubeJS 1.1.0.65 installs its own pack in this same Forge list.
        List<IResourcePack> packs = net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                FMLClientHandler.class, FMLClientHandler.instance(), "resourcePackList");
        WoodPack pack = new WoodPack();
        packs.add(pack);
        // Forge has already performed its initial reload before the block registry event.
        net.minecraft.client.resources.IResourceManager manager =
                net.minecraft.client.Minecraft.getMinecraft().getResourceManager();
        if (manager instanceof net.minecraft.client.resources.SimpleReloadableResourceManager)
            ((net.minecraft.client.resources.SimpleReloadableResourceManager) manager).reloadResourcePack(pack);
    }

    private WoodPack() {
        Map<String, StringBuilder> names = new HashMap<>();
        ScriptWood.blocks.forEach((key, family) -> {
            String domain = key.getNamespace();
            domains.add(domain);
            boolean loom = key.getPath().endsWith("_loom");
            family.assets(key.toString(), loom, false, true, (path, json) ->
                    resources.put(new ResourceLocation(domain, path + ".json"), json.toString().getBytes(StandardCharsets.UTF_8)));
            names.computeIfAbsent(domain, ignored -> new StringBuilder()).append("tile.").append(domain).append('.')
                    .append(key.getPath()).append(".name=").append(family.label).append(loom ? " Loom" : " Barrel").append('\n');
        });
        names.forEach((domain, text) -> resources.put(new ResourceLocation(domain, "lang/en_us.lang"),
                text.toString().getBytes(StandardCharsets.UTF_8)));
    }

    @Override public InputStream getInputStream(ResourceLocation key) throws IOException {
        byte[] bytes = resources.get(key);
        if (bytes == null) throw new FileNotFoundException(key.toString());
        return new ByteArrayInputStream(bytes);
    }

    @Override public boolean resourceExists(ResourceLocation key) { return resources.containsKey(key); }
    @Override public Set<String> getResourceDomains() { return Collections.unmodifiableSet(domains); }
    @Override public <T extends IMetadataSection> T getPackMetadata(MetadataSerializer serializer, String key) { return null; }
    @Override public java.awt.image.BufferedImage getPackImage() { return null; }
    @Override public String getPackName() { return "Firstworks scripted wood"; }
}
