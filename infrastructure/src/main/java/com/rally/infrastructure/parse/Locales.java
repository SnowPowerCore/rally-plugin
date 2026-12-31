package com.rally.infrastructure.parse;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Locale-code resolution shared by messages, items and inventory titles: exact code ({@code ru}),
 * then language prefix ({@code ru_ru} → {@code ru}), then the given fallback. English is the
 * implicit fallback of every config.
 */
public final class Locales {

    private Locales() {}

    /** Best matching value of the map for the locale, or the fallback. */
    public static String pick(Map<String, String> map, String locale, String fallback) {
        String match = pickKey(map, locale);
        return match == null ? fallback : map.get(match);
    }

    /** Best matching list of the map for the locale, or the fallback. */
    public static List<String> pickList(
            Map<String, List<String>> map, String locale, List<String> fallback) {
        String match = pickKey(map, locale);
        return match == null ? fallback : map.get(match);
    }

    private static String pickKey(Map<?, ?> map, String locale) {
        if (map == null || map.isEmpty() || locale == null || locale.isBlank()) {
            return null;
        }
        String code = locale.toLowerCase(Locale.ROOT);
        if (map.containsKey(code)) {
            return code;
        }
        int underscore = code.indexOf('_');
        if (underscore > 0) {
            String language = code.substring(0, underscore);
            if (map.containsKey(language)) {
                return language;
            }
        }
        return null;
    }
}
