package com.nstut.firstworks;

final class Exposure {
    static boolean submerged(double x, double y, double z, double top, int fill) {
        return fill > 0 && y <= (6 + 3 * fill) / 16.0 && top > .25
                && x > .125 && x < .875 && z > .125 && z < .875;
    }

    static double multiplier(boolean quenched, double biomeTemperature) {
        if (quenched) return 10;
        if (!PortSettings.active.enableAmbientCooling || !Double.isFinite(biomeTemperature)) return 1;
        return Math.max(.5, Math.min(2, 1.5 - biomeTemperature));
    }

    static double cool(double degrees, double multiplier, int maximum) {
        return cool(degrees, multiplier, maximum, 3600);
    }

    static double cool(double degrees, double multiplier, int maximum, int capacity) {
        return Math.max(20, degrees - (maximum - 20.0) / HeatInventory.validCapacity(capacity) * multiplier);
    }
}
