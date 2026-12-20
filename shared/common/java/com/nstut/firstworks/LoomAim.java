package com.nstut.firstworks;

/** A ray intersecting the loom track, expressed in the north-facing frame. */
final class LoomAim {
    static final double DEPTH = 5.35 / 16;
    final double across, height, distance;

    private LoomAim(double across, double height, double distance) {
        this.across = across;
        this.height = height;
        this.distance = distance;
    }

    static LoomAim intersect(String facing, double x, double y, double z, double dx, double dy, double dz, double reach) {
        double u, v, du, dv;
        switch (facing) {
            case "north": u = x; v = z; du = dx; dv = dz; break;
            case "south": u = 1 - x; v = 1 - z; du = -dx; dv = -dz; break;
            case "east": u = z; v = 1 - x; du = dz; dv = -dx; break;
            case "west": u = 1 - z; v = x; du = -dz; dv = dx; break;
            default: return null;
        }
        if (!Double.isFinite(u + v + y + du + dv + dy + reach) || Math.abs(dv * reach) < .00001) return null;
        double distance = (DEPTH - v) / dv;
        if (distance < 0 || distance > reach) return null;
        double across = u + du * distance, height = y + dy * distance;
        if (across < -.3 || across > 1.3 || height < .1 || height > 1.1) return null;
        return new LoomAim(across, height, distance);
    }
}
