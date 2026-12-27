package com.nstut.firstworks;

import java.util.function.DoubleSupplier;

final class FibreHarvest {
    private FibreHarvest() {}

    // FirstworksConfig.PLANT_FIBRE_HAND_CHANCE default on 1.21.1.
    static boolean succeeds(boolean knife, DoubleSupplier random) {
        return PortSettings.active.enablePlantFibreDrops && (knife || random.getAsDouble() < PortSettings.active.plantFibreHandChance);
    }
}
