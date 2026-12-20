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

    // Legacy item buffers store RGBA bytes in a little-endian int. Retain the sprite's opacity.
    static int blend(int vertex, int argb) {
        int alpha = argb >>> 24;
        int result = vertex & 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int channel = vertex >>> shift & 255;
            int target = argb >>> (16 - shift) & 255;
            result |= ((channel * (255 - alpha) + target * alpha + 127) / 255) << shift;
        }
        return result;
    }

    private HeatColor() {}
}
