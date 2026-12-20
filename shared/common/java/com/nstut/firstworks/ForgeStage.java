package com.nstut.firstworks;

/** Keep the input item available when the matching client resource pack is absent. */
final class ForgeStage extends StationView {
    final String model;

    ForgeStage(String item, int step, int total, int glow, String secondary, String model) {
        super("stone_anvil", item, step, total, glow, 0, 0, secondary);
        this.model = model;
    }

    @Override String appearance(boolean second) { return second ? "" : model; }

    static boolean valid(String name) {
        return name.matches("[a-z0-9_.-]+:forge_workpieces/[a-z0-9_./-]+")
                && !name.contains("..") && !name.contains("//") && !name.endsWith("/");
    }
}
