package com.nstut.firstworks.content.workshop;

import java.math.BigDecimal;
import java.math.RoundingMode;

public enum TemperatureUnit {
    CELSIUS("°C"), FAHRENHEIT("°F"), KELVIN("K");
    private final String symbol;
    TemperatureUnit(String symbol) { this.symbol = symbol; }
    public double convert(double celsius) {
        return switch (this) {
            case CELSIUS -> celsius;
            case FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0;
            case KELVIN -> celsius + 273.15;
        };
    }
    public String format(double celsius) {
        // Gameplay thresholds are whole Celsius degrees. Round down in that
        // scale first so a sub-threshold reading never displays as ready.
        double tenths = Math.floor(celsius * 10) / 10;
        return BigDecimal.valueOf(convert(tenths)).setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString() + symbol;
    }
}
