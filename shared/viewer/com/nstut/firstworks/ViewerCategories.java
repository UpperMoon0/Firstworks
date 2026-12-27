package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ViewerCategories {
    private ViewerCategories() {}

    static List<String> required() {
        List<String> ids = new ArrayList<>(Arrays.asList(ProcessDisplay.categories()));
        // Only optional pack recipes and some GameTest fixtures use the old combined station.
        ids.remove("crucible_furnace");
        ids.addAll(Arrays.asList("smelting", "casting", "air_compression"));
        if (PortSettings.active.crucibleBoostTemperature > PortSettings.active.crucibleBaseTemperature)
            ids.add("air_heating");
        if (PortSettings.active.enableResinScarring) ids.add("resin_collection");
        return ids;
    }

    static boolean copperCharge(String raw, String ingot) {
        return Foundry.pages(HeatData.RAW, ingot).stream().anyMatch(page -> "smelt".equals(page.action)
                && raw.equals(page.input) && page.count == 3 && Foundry.BILLET.equals(page.output));
    }
}
