package com.nstut.firstworks;

/** Same ARGB curve as the reference HeatGlowModel, evaluated at render time. */
final class HeatColor {
    static int color(double degrees, int maximum) {
        if (!Double.isFinite(degrees) || maximum <= 20 || degrees <= 20) return 0;
        float fraction = (float) Math.min(1, (degrees - 20) / (maximum - 20));
        int alpha = Math.round(200 * fraction);
        if (alpha == 0) return 0;
        return alpha << 24 | 255 << 16 | Math.round(55 + 155 * fraction) << 8 | Math.round(12 + 85 * fraction);
    }

    static int rgba(int argb) {
        return (argb & 0xff00ff00) | (argb & 255) << 16 | (argb >> 16 & 255);
    }

    private HeatColor() {}
}
