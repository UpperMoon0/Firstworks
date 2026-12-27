package com.nstut.firstworks;

/** Open barrel contents. The step field carries total millibuckets and the output tank takes color priority. */
final class BarrelView extends StationView {
    BarrelView(String primary, String secondary, int amount, boolean tannin) {
        this(primary, secondary, amount, tannin, "", "");
    }

    final String fluid;
    final Object surfaceData;
    final int surfaceAmount;
    private final String firstLook, secondLook;
    @Override String appearance(boolean second) { return second ? secondLook : firstLook; }

    BarrelView(String primary, String secondary, int amount, boolean tannin, String firstLook, String secondLook) {
        this(primary, secondary, amount, tannin, firstLook, secondLook, "");
    }

    BarrelView(String primary, String secondary, int amount, boolean tannin, String firstLook, String secondLook, String fluid) {
        this(primary, secondary, amount, tannin, firstLook, secondLook, fluid, amount, null);
    }

    BarrelView(String primary, String secondary, int amount, boolean tannin, String firstLook, String secondLook,
               String fluid, int surfaceAmount, Object surfaceData) {
        super("barrel", primary, Math.min(amount, BarrelProcess.CAPACITY), BarrelProcess.CAPACITY,
                0, 0, tannin ? 1 : 0, secondary);
        this.surfaceAmount = surfaceAmount;
        this.surfaceData = surfaceData;
        this.fluid = amount == 0 ? "" : fluid.isEmpty() ? (tannin ? BarrelRule.TANNIN : BarrelRule.WATER) : fluid;
        this.firstLook = firstLook;
        this.secondLook = secondLook;
    }

    static <S> StationView snapshot(BarrelInventory<S> slots, boolean sealed) {
        if (sealed) return EMPTY;
        S first = slots.input, second = slots.output;
        if (slots.count(slots.byproduct) > 0) {
            if (slots.count(second) == 0) second = slots.byproduct;
            else first = slots.byproduct;
        }
        String input = slots.count(first) > 0 ? slots.id(first) : "";
        String output = slots.count(second) > 0 ? slots.id(second) : "";
        BarrelProcess process = slots.process;
        int amount = process.amount(false) + process.amount(true);
        if (amount == 0 && input.isEmpty() && output.isEmpty()) return EMPTY;
        return new BarrelView(input.isEmpty() ? output : input, input.isEmpty() ? "" : output,
                amount, BarrelRule.TANNIN.equals(process.fluid(process.brewed > 0)),
                input.isEmpty() && output.isEmpty() ? "" : slots.appearance(input.isEmpty() ? second : first),
                input.isEmpty() || output.isEmpty() ? "" : slots.appearance(second),
                process.fluid(process.brewed > 0), process.amount(process.brewed > 0),
                process.brewed > 0 ? null : process.inputData);
    }

    @Override boolean same(StationView other) {
        if (!(other instanceof BarrelView) || !super.same(other)) return false;
        BarrelView view = (BarrelView) other;
        return fluid.equals(view.fluid) && surfaceAmount == view.surfaceAmount
                && java.util.Objects.equals(surfaceData, view.surfaceData);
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
