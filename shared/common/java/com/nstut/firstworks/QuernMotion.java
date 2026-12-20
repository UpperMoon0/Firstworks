package com.nstut.firstworks;

/** Advance the reference runner once per game tick, independent of frame rate. */
final class QuernMotion {
    private int steps;
    private long tick;
    private double previous, angle, target, minimum;

    void update(int next, int work, long now, boolean animate) {
        int distance = next - steps;
        if (!animate || distance < 0 || now < tick) {
            previous = angle = target = (next & 7) * 45.0;
            tick = now;
        } else {
            advance(now);
            target += distance * 45.0;
        }
        minimum = Math.max(22.5, Math.min(180, work * 9.0));
        steps = next;
    }

    private void advance(long now) {
        while (tick < now && angle < target) {
            previous = angle;
            double diff = target - angle;
            angle += Math.min(diff, Math.max(minimum, diff * .65));
            tick++;
        }
        if (tick < now) {
            previous = angle;
            tick = now;
        }
    }

    float rotation(long now, float partial) {
        advance(now);
        return (float) ((previous + (angle - previous) * partial) % 360);
    }
}
