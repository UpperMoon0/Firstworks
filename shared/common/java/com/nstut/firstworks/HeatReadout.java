package com.nstut.firstworks;

import com.nstut.firstworks.content.workshop.ThermalModel;
import java.math.BigDecimal;
import java.math.RoundingMode;

final class HeatReadout {
    enum Unit {
        CELSIUS, FAHRENHEIT, KELVIN;

        String format(double degrees) {
            double value = Math.floor(degrees * 10) / 10;
            if (this == FAHRENHEIT) value = value * 9 / 5 + 32;
            if (this == KELVIN) value += 273.15;
            return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                    + (this == KELVIN ? "K" : this == FAHRENHEIT ? "\u00b0F" : "\u00b0C");
        }
    }

    final String state;
    final int seconds;

    HeatReadout(String item, ManualRecipe forge, double degrees, double rate, double endpoint) {
        if (forge != null && forge.heatTicks > 0) {
            state = degrees >= forge.minimum ? "workable" : degrees > 20 ? "warm" : "cold";
            seconds = degrees >= forge.minimum && endpoint < forge.minimum && rate > 0
                    ? ThermalModel.workableSeconds(degrees, forge.minimum, rate) : -1;
        } else {
            state = degrees <= 20 ? "cold" : item.equals("firstworks:cast_copper_billet") ? "annealing" : "hot";
            seconds = -1;
        }
    }
}
