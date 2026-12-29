package com.rally.infrastructure.parse;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LocalesTest {

    private static final Map<String, String> NAMES = Map.of("ru", "Русский", "en", "English");

    @Test
    void exactLocaleCodeWins() {
        assertThat(Locales.pick(NAMES, "ru", "fallback")).isEqualTo("Русский");
    }

    @Test
    void clientTagFallsBackToItsLanguagePart() {
        assertThat(Locales.pick(NAMES, "ru_ru", "fallback")).isEqualTo("Русский");
        assertThat(Locales.pick(NAMES, "en_US", "fallback")).isEqualTo("English");
    }

    @Test
    void unsupportedLocaleUsesTheFallback() {
        assertThat(Locales.pick(NAMES, "de", "fallback")).isEqualTo("fallback");
        assertThat(Locales.pick(NAMES, "", "fallback")).isEqualTo("fallback");
        assertThat(Locales.pick(NAMES, null, "fallback")).isEqualTo("fallback");
    }

    @Test
    void listVariantBehavesTheSame() {
        Map<String, List<String>> lore = Map.of("ru", List.of("Строка"));
        assertThat(Locales.pickList(lore, "ru_ru", List.of("Line"))).containsExactly("Строка");
        assertThat(Locales.pickList(lore, "de", List.of("Line"))).containsExactly("Line");
    }
}
