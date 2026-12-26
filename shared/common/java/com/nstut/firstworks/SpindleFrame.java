package com.nstut.firstworks;

final class SpindleFrame {
    static float property(int ticks) {
        return ((ticks + 7) % 8 + 1) / 8F;
    }

    private SpindleFrame() {}
}
