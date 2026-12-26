package com.nstut.firstworks;

import java.util.Map;
import java.util.WeakHashMap;

/** Server-side gesture state. Shared across all loaders. */
public final class Handwork {
    private static final Map<Object, Integer> preferences = new WeakHashMap<>();
    private Handwork() {}

    public static void prefer(Object player, int ticks) {
        if (ticks >= 1 && ticks <= 20) preferences.put(player, ticks);
        else preferences.remove(player);
    }

    public static int tapTicks(Object player, int fallback, int minimum, int maximum) {
        int ticks = preferences.getOrDefault(player, fallback);
        if (minimum > maximum) return fallback;
        return Math.max(minimum, Math.min(maximum, ticks));
    }

    private static final Map<Object, Preview> previews = new WeakHashMap<>();
    private static final class Preview {
        final Object tool, input;
        final int count;
        long tick;
        Preview(Object tool, Object input, int count, long tick) {
            this.tool = tool; this.input = input; this.count = count; this.tick = tick;
        }
    }

    public static boolean previewChanged(Object player, Object tool, Object input, int count, long now) {
        Preview last = previews.get(player);
        if (last != null && last.tool == tool && last.input == input && last.count == count
                && now >= last.tick && now - last.tick <= 1) {
            last.tick = now;
            return false;
        }
        previews.put(player, new Preview(tool, input, count, now));
        return true;
    }

    public static String bar(int progress, int total) {
        int filled = Math.min(10, progress * 10 / Math.max(1, total));
        return "[" + "||||||||||".substring(0, filled) + "..........".substring(filled) + "]";
    }

}
