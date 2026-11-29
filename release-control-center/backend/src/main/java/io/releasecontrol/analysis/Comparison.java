package io.releasecontrol.analysis;

public enum Comparison {
    /** value must be greater than or equal to the threshold (boundary passes). */
    AT_LEAST(">="),
    /** value must be less than or equal to the threshold (boundary passes). */
    AT_MOST("<=");

    private final String symbol;

    Comparison(String symbol) { this.symbol = symbol; }

    public String symbol() { return symbol; }

    boolean satisfied(double value, double threshold) {
        return this == AT_LEAST ? value >= threshold : value <= threshold;
    }
}
