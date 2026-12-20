package com.nstut.firstworks;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Client palette indexed by the mask coordinates. Rebuilt on the next draw after model baking. */
final class BarkPixels {
    interface Loader { InputStream open(String id) throws IOException; }
    private static final java.util.Map<String, int[]> cache = new java.util.concurrent.ConcurrentHashMap<>();

    static void clear() { cache.clear(); }

    static int color(String wood, int pixel, boolean legacy, Loader loader) {
        if (pixel < 0 || pixel > 255) return -1;
        int[] palette = cache.get(wood);
        if (palette == null) {
            if (wood.isEmpty() || wood.length() > 128 || wood.contains("..")
                    || !wood.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+") || cache.size() >= 512) wood = "oak";
            palette = cache.computeIfAbsent(wood, key -> build(key, legacy, loader));
        }
        return palette[pixel];
    }

    private static BufferedImage read(Loader loader, String sprite) {
        try (InputStream stream = loader.open(sprite.replace(":", ":textures/") + ".png")) {
            return ImageIO.read(stream);
        } catch (IOException missing) {
            return null;
        }
    }

    private static int[] build(String wood, boolean legacy, Loader loader) {
        BufferedImage log = read(loader, WoodFamily.barkTexture(wood, legacy));
        if (log == null) log = read(loader, legacy ? "minecraft:blocks/log_oak" : "minecraft:block/oak_log");
        BufferedImage shade = read(loader, "firstworks:item/tree_bark_shade");
        int[] result = new int[256];
        for (int i = 0; i < 256; i++) {
            int x = i % 16, y = i / 16;
            int base = log == null ? 0xff997345 : log.getRGB(x * log.getWidth() / 16,
                    y * Math.min(log.getWidth(), log.getHeight()) / 16);
            int overlay = shade == null ? 0 : shade.getRGB(x * shade.getWidth() / 16, y * shade.getHeight() / 16);
            float weight = (overlay >>> 24) / 255F * .45F;
            int color = base & 0xff000000;
            for (int shift = 0; shift <= 16; shift += 8) {
                int channel = base >> shift & 255;
                int shaded = channel * (overlay >> shift & 255) / 255;
                color |= (int) (channel * (1 - weight) + shaded * weight) << shift;
            }
            result[i] = color;
        }
        return result;
    }

    private BarkPixels() {}
}
