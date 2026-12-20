package com.nstut.firstworks;

final class SpindleFrame {
    static float property(int ticks) {
        switch ((ticks / 2) % 4) {
            case 1: return .34F;
            case 2: return .67F;
            case 3: return 1F;
            default: return 0;
        }
    }

    private SpindleFrame() {}
}
