package com.rally.core;

/**
 * Formats checkpoint deltas with an explicit sign, keeping the magnitude
 * formatting in one place.
 */
public final class DeltaFormat {

    private DeltaFormat() {
    }

    /** Signed seconds with two decimals: {@code -1.25s} or {@code +0.40s}. */
    public static String formatSignedMillis(long deltaMillis) {
        double seconds = deltaMillis / 1000.0;
        return (deltaMillis >= 0 ? "+" : "") + String.format("%.2fs", seconds);
    }
}
