package com.nstut.firstworks;

abstract class ProcessingSlots<S> {
    S input;
    S output;

    ProcessingSlots(S empty) {
        input = output = empty;
    }

    boolean event(String action, boolean starting, String id, S input, S result, S catalyst) { return false; }

    abstract int count(S stack);
    abstract int limit(S stack);
    abstract S copy(S stack, int count);
    abstract String id(S stack);
    abstract boolean same(S a, S b);
    abstract S create(String item, int count);
    abstract void consume(S stack, int count);
}
