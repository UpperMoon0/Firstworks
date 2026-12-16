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
    /** Cooling recipes can define distinct entry and completion points within one tenth. */
    public String formatThreshold(double celsius) {
        BigDecimal value = BigDecimal.valueOf(celsius);
        BigDecimal converted = switch (this) {
            case CELSIUS -> value;
            case FAHRENHEIT -> value.multiply(BigDecimal.valueOf(1.8)).add(BigDecimal.valueOf(32));
            case KELVIN -> value.add(BigDecimal.valueOf(273.15));
        };
        return converted.stripTrailingZeros().toPlainString() + symbol;
    }

    public String format(double celsius) {
        // Forging and handling thresholds are whole Celsius degrees. Round down in that
        // scale first so a sub-threshold reading never displays as ready.
        double tenths = Math.floor(celsius * 10) / 10;
        return BigDecimal.valueOf(convert(tenths)).setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString() + symbol;
    }
}
