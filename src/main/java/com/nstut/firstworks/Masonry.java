package com.nstut.firstworks;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Exact recipe paths only. Never remove a pack recipe by prefix or by output. */
final class Masonry {
    final Set<String> vanilla = new HashSet<>();
    final Set<String> bound = new HashSet<>();

    Masonry(String target) {
        boolean legacy = target.endsWith("1.12.2");
        boolean modern = target.contains("26.");
        vanilla.addAll(Arrays.asList(legacy ? "brick_block" : "bricks", "prismarine_bricks"));
        bound.add("mortar_bound_brick_block");
        bound.add("mortar_bound_prismarine_bricks");
        family("stone_bricks", legacy ? "stonebrick" : "stone_bricks");
        family("end_stone_bricks", legacy ? "end_bricks" : "end_stone_bricks");
        family("nether_bricks", legacy ? "nether_brick" : "nether_bricks");
        family("red_nether_bricks", legacy ? "red_nether_brick" : "red_nether_bricks");
        if (legacy) return;

        vanilla.addAll(Arrays.asList("brick", "quartz_bricks_from_quartz_block_stonecutting"));
        family("quartz_bricks", "quartz_bricks");
        family("polished_blackstone_bricks", "polished_blackstone_bricks");
        cuts("stone_brick", "stone");
        if (!modern) {
            vanilla.remove("stone_brick_wall_from_stone_stonecutting");
            vanilla.add("stone_brick_walls_from_stone_stonecutting");
        }
        vanilla.add(modern ? "chiseled_stone_bricks_from_stone_stonecutting" : "chiseled_stone_bricks_stone_from_stonecutting");
        cuts("end_stone_brick", "end_stone");
        cuts("polished_blackstone_brick", "blackstone", "polished_blackstone");
        if (target.endsWith("1.16.5")) return;

        family("mud_bricks", "mud_bricks");
        family("deepslate_bricks", "deepslate_bricks");
        for (String shape : Arrays.asList("deepslate_brick", "deepslate_tile")) {
            cuts(shape, "cobbled_deepslate", "polished_deepslate");
            if (modern) cuts(shape, "deepslate");
        }
        if (target.endsWith("1.20.1")) return;

        family("tuff_bricks", "tuff_bricks");
        cuts("tuff_brick", "tuff", "polished_tuff");
        vanilla.add("chiseled_tuff_bricks_from_tuff_stonecutting");
        vanilla.add("chiseled_tuff_bricks_from_polished_tuff_stonecutting");
        if (modern) family("resin_bricks", "resin_bricks");
        if (target.endsWith("26.2")) {
            family("cinnabar_bricks", "cinnabar_bricks");
            family("sulfur_bricks", "sulfur_bricks");
            cuts("cinnabar_brick", "cinnabar", "polished_cinnabar");
            cuts("sulfur_brick", "sulfur", "polished_sulfur");
        }
    }

    private void family(String name, String id) {
        vanilla.add(id);
        bound.add("mortar_bound_" + name);
    }

    private void cuts(String shape, String... sources) {
        for (String source : sources)
            for (String suffix : Arrays.asList("s", "_stairs", "_slab", "_wall"))
                vanilla.add(shape + suffix + "_from_" + source + "_stonecutting");
    }
}
