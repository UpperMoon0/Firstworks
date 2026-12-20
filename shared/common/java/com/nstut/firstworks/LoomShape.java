package com.nstut.firstworks;

/** Local loom bounds, in sixteenths. Only the frame collides with entities. */
final class LoomShape {
    private static final double[][] NORTH = {
        {.75, 0, 2, 4.25, 1.75, 14}, {11.75, 0, 2, 15.25, 1.75, 14},
        {1.25, 1, 6.25, 3.75, 15, 9.75}, {12.25, 1, 6.25, 14.75, 15, 9.75},
        {.5, 13.75, 5.25, 15.5, 16, 10.75}, {2.5, 2.75, 5.5, 13.5, 4.25, 10.5},
        {3, 11.5, 5.75, 13, 13, 10.25}, {3, 5.25, 5.75, 13, 6.75, 10.25}
    };

    static double[][] frame(int turns) {
        double[][] boxes = new double[NORTH.length][];
        for (int i = 0; i < boxes.length; i++) boxes[i] = rotate(turns, NORTH[i].clone());
        return boxes;
    }

    static <S> double[] grip(int turns, LoomInventory<S> slots, StationView display) {
        // Server inventories are authoritative. Clients only receive a display snapshot.
        if (display instanceof LoomView) return grip(turns, ((LoomView) display).center());
        if (slots.count(slots.input) == 0 && slots.count(slots.output) == 0) return null;
        return grip(turns, .3F + .4F * slots.shuttle);
    }

    static double[] grip(int turns, double center) {
        double x = center * 16;
        return rotate(turns, new double[]{x - 3.5, 8.1, 4.45, x + 3.5, 9.9, 6.25});
    }

    private static double[] rotate(int turns, double[] box) {
        for (int i = 0; i < turns; i++) {
            double x = box[0], x2 = box[3];
            box[0] = 16 - box[5];
            box[3] = 16 - box[2];
            box[2] = x;
            box[5] = x2;
        }
        return box;
    }
}
