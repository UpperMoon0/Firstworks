package com.nstut.firstworks;

/** Open barrel contents. The step field carries total millibuckets and the output tank takes color priority. */
final class BarrelView extends StationView {
    BarrelView(String primary, String secondary, int amount, boolean tannin) {
        this(primary, secondary, amount, tannin, "", "");
    }

    private final String firstLook, secondLook;
    @Override String appearance(boolean second) { return second ? secondLook : firstLook; }

    BarrelView(String primary, String secondary, int amount, boolean tannin, String firstLook, String secondLook) {
        super("barrel", primary, Math.min(amount, BarrelProcess.CAPACITY), BarrelProcess.CAPACITY,
                0, 0, tannin ? 1 : 0, secondary);
        this.firstLook = firstLook;
        this.secondLook = secondLook;
    }

    static <S> StationView snapshot(BarrelInventory<S> slots, boolean sealed) {
        if (sealed) return EMPTY;
        String input = slots.count(slots.input) > 0 ? slots.id(slots.input) : "";
        String output = slots.count(slots.output) > 0 ? slots.id(slots.output) : "";
        BarrelProcess process = slots.process;
        int amount = process.amount(false) + process.amount(true);
        if (amount == 0 && input.isEmpty() && output.isEmpty()) return EMPTY;
        return new BarrelView(input.isEmpty() ? output : input, input.isEmpty() ? "" : output,
                amount, BarrelRule.TANNIN.equals(process.fluid(process.brewed > 0)),
                input.isEmpty() && output.isEmpty() ? "" : slots.appearance(input.isEmpty() ? slots.output : slots.input),
                input.isEmpty() || output.isEmpty() ? "" : slots.appearance(slots.output));
    }

    private float surface() {
        return (2.05F + 11.55F * step / total) / 16F;
    }

    @Override Part[] parts(float facing, float elapsed) {
        if (step == 0) return NONE;
        return new Part[] {new Part(features == 0 ? "barrel_water" : "barrel_tannin",
                .5F, surface(), .5F, 0, 0, false)};
    }

    private Pose floating(float x) {
        return new Pose(x, Math.min(.86F, surface() + .035F), .5F, .34F, .34F, .34F, 0, true);
    }

    @Override Pose pose(float elapsed) { return floating(secondary.isEmpty() ? .5F : .37F); }
    @Override Pose secondaryPose() { return floating(.63F); }
}
