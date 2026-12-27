package com.nstut.firstworks;

final class MaterialTips {
    private MaterialTips() {}

    static String key(String item) {
        return "firstworks:tree_bark".equals(item) && PortSettings.active.enableBarkDrops
                ? "tooltip.firstworks.tree_bark.obtain" : null;
    }
}
