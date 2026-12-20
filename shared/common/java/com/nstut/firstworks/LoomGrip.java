package com.nstut.firstworks;

import java.lang.ref.WeakReference;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Capture before vanilla use. Only the first sample must touch the shuttle. */
final class LoomGrip<P> {
    private WeakReference<Object> world = new WeakReference<>(null);
    private P held;

    P update(Object level, boolean using, P target, Predicate<P> tracks, Predicate<P> shuttle, Consumer<P> release) {
        if (level == null) {
            held = null;
            return null;
        }
        if (world.get() != level) {
            world = new WeakReference<>(level);
            held = null;
        }
        if (held != null && (!using || !tracks.test(held))) {
            release.accept(held);
            held = null;
        }
        if (using && held == null && target != null && shuttle.test(target)) held = target;
        return held;
    }
}
