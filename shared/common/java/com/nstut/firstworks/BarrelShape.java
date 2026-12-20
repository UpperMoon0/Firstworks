package com.nstut.firstworks;

/** Model coordinates in sixteenths. The knob projects two pixels above the block. */
final class BarrelShape {
    static final int[][] OPEN = {
        {1, 0, 1, 15, 2, 15},
        {1, 2, 1, 15, 14, 3}, {1, 2, 13, 15, 14, 15},
        {1, 2, 3, 3, 14, 13}, {13, 2, 3, 15, 14, 13}
    };
    static final int[][] LID = {
        {2, 14, 2, 14, 15, 14},
        {1, 15, 1, 15, 16, 3}, {1, 15, 13, 15, 16, 15},
        {1, 15, 3, 3, 16, 13}, {13, 15, 3, 15, 16, 13},
        {3, 15, 7, 13, 16, 9},
        {6, 16, 6, 10, 17, 10}, {5, 17, 5, 11, 18, 11}
    };
}
