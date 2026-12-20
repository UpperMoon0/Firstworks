package com.nstut.firstworks;

/** The hardware run never writes to the Use binding. Require separate press/release pairs. */
final class MouseProbe {
    static final boolean physical = "true".equals(System.getenv("FIRSTWORKS_PHYSICAL"));
    private static boolean mortarDown, mortarUp, loomDown;
    private static String shown = "";

    static String frame(int ticks, int releasedAt, int weaving) {
        String prefix = System.getenv("FIRSTWORKS_CAPTURE");
        if (prefix == null || !prefix.matches("[a-f0-9]{12}")) return null;
        // Wait for chunk meshes to arrive before recording the mortar.
        if (releasedAt > 0 && ticks == releasedAt + 12) return prefix + "-mortar.png";
        return weaving == 14 ? prefix + "-loom.png" : null;
    }

    static void observe(boolean down, int progress, int weaving, boolean moved, java.util.function.Consumer<String> prompt) {
        if (!physical) return;
        String instruction;
        if (weaving == 0) {
            mortarDown |= down;
            mortarUp |= mortarDown && !down && progress >= 6;
            instruction = mortarUp ? "Wait for the loom" : progress >= 6 ? "Release right mouse" : "Hold right mouse to grind";
        } else {
            loomDown |= mortarUp && down;
            instruction = moved ? "Release right mouse" : "Hold right mouse and drag across the loom";
        }
        if (!instruction.equals(shown)) {
            shown = instruction;
            prompt.accept(shown);
        }
    }

    static void verify(boolean down) {
        if (!physical) return;
        if (!mortarUp || !loomDown || down) throw new AssertionError("Missing physical button transitions");
        System.out.println("FIRSTWORKS_PHYSICAL_PASS");
    }
}
