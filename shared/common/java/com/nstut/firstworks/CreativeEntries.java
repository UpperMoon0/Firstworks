package com.nstut.firstworks;

import java.util.function.Consumer;

/** Shared creative inventory variants, encoded exactly like the in-world item display. */
final class CreativeEntries {
    static final String ICON = "firstworks:barrel";

    static boolean includes(String id, boolean workshopVariant) {
        return workshopVariant || id.startsWith("firstworks:") && !Foundry.OLD_GOLD_BILLET.equals(id);
    }

    static void appearances(String id, Consumer<String> add) {
        if ("firstworks:tree_bark".equals(id)) {
            for (String name : BarrelData.BLOCKS)
                add.accept(name.equals("barrel") ? "oak" : name.substring(0, name.length() - "_barrel".length()));
        } else if (WorkshopCraft.RAW.equals(id) || WorkshopCraft.CLEAN.equals(id)) {
            for (int color = 0; color < 16; color++) add.accept(Integer.toHexString(color));
        } else {
            add.accept("");
        }
    }

    private CreativeEntries() {}
}
