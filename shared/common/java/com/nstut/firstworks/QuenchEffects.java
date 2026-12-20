package com.nstut.firstworks;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Bound steam and sound traffic even when many entities share the same coolant. */
final class QuenchEffects {
    private final Map<Object, Map<Long, Long>> levels = new WeakHashMap<>();

    synchronized boolean emit(Object level, long pos, long now, CoolingProfiles.Profile medium,
                              double previous, double degrees) {
        if (degrees <= 100 || !Double.isFinite(degrees) || degrees >= previous || medium.multiplier <= 1
                || CoolingProfiles.AIR.equals(medium.medium)) return false;
        Map<Long, Long> positions = levels.computeIfAbsent(level, ignored -> new HashMap<>());
        if (now - positions.getOrDefault(pos, now - 20) < 20) return false;
        if (positions.size() >= 4096) {
            positions.values().removeIf(last -> now - last > 40);
            if (positions.size() >= 4096 && !positions.containsKey(pos)) return false;
        }
        positions.put(pos, now);
        return true;
    }

    static boolean bubbles(CoolingProfiles.Profile contact) {
        return !CoolingProfiles.SNOW.equals(contact.medium) && !CoolingProfiles.ICE.equals(contact.medium);
    }
}
