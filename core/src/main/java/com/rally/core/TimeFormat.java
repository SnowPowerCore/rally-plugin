package com.rally.core;

/**
 * Elapsed-time formatting shared by chat, scoreboards and leaderboards.
 */
public final class TimeFormat {

    private TimeFormat() {
    }

    /** {@code m:ss.SS} or {@code h:mm:ss.SS} for long runs; negative input yields "—". */
    public static String format(long millis) {
        if (millis < 0) {
            return "—";
        }
        long cs = (millis % 1000) / 10;
        long totalSeconds = millis / 1000;
        long seconds = totalSeconds % 60;
        long minutes = (totalSeconds / 60) % 60;
        long hours = totalSeconds / 3600;
        if (hours > 0) {
            return String.format("%d:%02d:%02d.%02d", hours, minutes, seconds, cs);
        }
        return String.format("%d:%02d.%02d", minutes, seconds, cs);
    }
}
