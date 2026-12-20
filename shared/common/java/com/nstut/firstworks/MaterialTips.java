package com.nstut.firstworks;

final class MaterialTips {
    private MaterialTips() {}

    static String key(String item) {
        switch (item) {
            case "firstworks:raw_ochre": return "tooltip.firstworks.raw_ochre";
            case "firstworks:ground_ochre": return "tooltip.firstworks.ground_ochre";
            case "firstworks:tree_bark": return "tooltip.firstworks.tree_bark.obtain";
            default: return null;
        }
    }
}
