package com.nstut.firstworks;

/** Jade option paths from the reference providers. Several stations share a block class on the ports. */
enum JadeSection {
    BARREL_PROGRESS, LOOM_PROGRESS, BRICK_MOLD_PROGRESS, MORTAR_PROGRESS, QUERN_PROGRESS,
    WORKSHOP_PROGRESS, BELLOWS_AIR, CHARCOAL_PILE, CHARCOAL_MOUND;

    final String path = name().toLowerCase(java.util.Locale.ROOT);

    static JadeSection manual(String name) {
        switch (name) {
            case "brick_mold": return BRICK_MOLD_PROGRESS;
            case "mortar_and_pestle": return MORTAR_PROGRESS;
            case "quern": return QUERN_PROGRESS;
            default: return WORKSHOP_PROGRESS;
        }
    }

    static JadeSection heat(HeatInventory.Station kind) {
        return kind == null ? BELLOWS_AIR : WORKSHOP_PROGRESS;
    }
}
