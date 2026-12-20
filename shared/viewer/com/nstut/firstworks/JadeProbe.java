package com.nstut.firstworks;

import java.util.function.Function;

/** Resolve the same components the installed overlay receives, using the live language table. */
final class JadeProbe {
    private static final String capture = System.getenv("FIRSTWORKS_CAPTURE");
    private static int ticks;

    static int scene(boolean released) {
        if (capture == null || !released) return 0;
        return ++ticks;
    }

    static String frame(String fallback) {
        if (ticks == 36) return capture + "-charcoal.png";
        if (ticks == 76) return capture + "-bellows.png";
        return fallback;
    }

    static boolean pending() {
        return capture != null && ticks < 82;
    }

    static void check(Function<String[], String> translate) {
        expect(translate, "Iron Ingot", "workshop.input", "3", "minecraft:iron_ingot");
        expect(translate, "Water", "barrel.input_fluid", "minecraft:water", "500");
        expect(translate, "Brick", "barrel.making_both", "minecraft:brick", "fluid@minecraft:water");
        expect(translate, "Water", "barrel.making_both", "minecraft:brick", "fluid@minecraft:water");
        expect(translate, "5 Charcoal", "charcoal_pile.stored", "5");
        expect(translate, "Crucible Furnace", "bellows.connected");
        expect(translate, "3 s", "bellows.air_reserve", "3");
        StationReadout view = new StationReadout();
        view.mound(true, 8, 1220, 6);
        if (!translate.apply(view.lines.get(3)).contains("1:01") || !translate.apply(view.lines.get(4)).contains("6 Charcoal"))
            throw new AssertionError("Charcoal countdown or expected yield missing");
        System.out.println("FIRSTWORKS_JADE_CLIENT_PASS");
    }

    private static void expect(Function<String[], String> translate, String expected, String... fields) {
        fields[0] = "jade.firstworks." + fields[0];
        String text = translate.apply(fields);
        if (!text.contains(expected) || text.contains("minecraft:") || text.contains("jade.firstworks."))
            throw new AssertionError(fields[0] + " rendered as " + text);
    }
}
