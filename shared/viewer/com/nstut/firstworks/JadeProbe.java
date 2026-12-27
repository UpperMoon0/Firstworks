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
        expect(translate, "Smelter", "bellows.connected");
        StationReadout air = new StationReadout();
        Airflow.Tank pump = new Airflow.Tank();
        pump.amount = 3;
        air.network(new Airflow.Grid(), pump, true);
        expectLine(translate, air, "bellows.air_reserve", "3 / " + PortSettings.active.bellowsCapacity + " mB");
        expectLine(translate, air, "air.production", PortSettings.active.bellowsProduction + " mB / stroke");
        StationReadout view = new StationReadout();
        view.mound(true, 8, 1220, 6);
        expectLine(translate, view, "charcoal_mound.carbonizing.remaining", "1:01");
        expectLine(translate, view, "charcoal_mound.expected_yield", "6 Charcoal");
        System.out.println("FIRSTWORKS_JADE_CLIENT_PASS");
    }

    private static void expectLine(Function<String[], String> translate, StationReadout view, String key, String expected) {
        for (String[] fields : view.lines) {
            if (fields[0].equals("jade.firstworks." + key)) {
                String text = translate.apply(fields);
                if (!text.contains(expected)) throw new AssertionError(key + " rendered as " + text);
                return;
            }
        }
        throw new AssertionError("Missing Jade line " + key);
    }

    private static void expect(Function<String[], String> translate, String expected, String... fields) {
        fields[0] = "jade.firstworks." + fields[0];
        String text = translate.apply(fields);
        if (!text.contains(expected) || text.contains("minecraft:") || text.contains("jade.firstworks."))
            throw new AssertionError(fields[0] + " rendered as " + text);
    }
}
