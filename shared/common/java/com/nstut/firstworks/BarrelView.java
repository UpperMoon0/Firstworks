package com.nstut.firstworks;

/** Open barrel contents. The step field carries total millibuckets and the output tank takes color priority. */
final class BarrelView extends StationView {
    BarrelView(String primary, String secondary, int amount, boolean tannin) {
        super("barrel", primary, Math.min(amount, BarrelProcess.CAPACITY), BarrelProcess.CAPACITY,
                0, 0, tannin ? 1 : 0, secondary);
    }

    static <S> StationView snapshot(BarrelInventory<S> slots, boolean sealed) {
        if (sealed) return EMPTY;
        String input = slots.count(slots.input) > 0 ? slots.id(slots.input) : "";
        String output = slots.count(slots.output) > 0 ? slots.id(slots.output) : "";
        BarrelProcess process = slots.process;
        int amount = process.amount(false) + process.amount(true);
        if (amount == 0 && input.isEmpty() && output.isEmpty()) return EMPTY;
        return new BarrelView(input.isEmpty() ? output : input, input.isEmpty() ? "" : output,
                amount, process.brewed > 0 || process.tannin > 0);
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
