package com.rally.plugin.runtime;

/**
 * Rank decoration shared by the sidebar's finished section and the stats
 * inventory: gold/silver/bronze for the top three, plain numbering after.
 */
public final class Medals {

    private Medals() {
    }

    public static String of(int rank) {
        return switch (rank) {
            case 1 -> "&6&l#1";
            case 2 -> "&7&l#2";
            case 3 -> "&c&l#3";
            default -> "&e#" + rank;
        };
    }
}
