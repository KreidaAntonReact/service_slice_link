package ru.service.slice.link.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UrlValidatorTest {

    @Test
    void requireValidUrl_acceptsHttps() {
        assertDoesNotThrow(() -> UrlValidator.requireValidUrl("https://example.com/path"));
    }

    @Test
    void requireValidUrl_rejectsBlank() {
        assertThrows(IllegalArgumentException.class, () -> UrlValidator.requireValidUrl(" "));
    }

    @Test
    void extractShortCode_fromFullShortUrl() {
        assertEquals("AbC123", UrlValidator.extractShortCode("https://clck.ru/AbC123"));
    }

    @Test
    void extractShortCode_wrongHost_throws() {
        assertThrows(
                IllegalArgumentException.class,
                () -> UrlValidator.extractShortCode("https://evil.com/AbC123")
        );
    }
}
