package ru.service.slice.link.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.service.slice.link.config.AppConfig;
import ru.service.slice.link.repository.UrlRepository;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class UrlServiceTest {
    private UrlService urlService;

    @BeforeEach
    void setUp() {
        urlService = new UrlService(new UrlRepository(), new BaseConversion(), new AppConfig());
    }

    @Test
    void convertToShortUrl_thenResolveLongUrl() {
        UUID userId = UUID.randomUUID();
        String code = urlService.convertToShortUrl("https://example.com/page", userId, 5);

        assertFalse(code.isBlank());
        assertEquals("https://example.com/page", urlService.getLongUrl(code));
    }

    @Test
    void updateLimit_changesLimitForOwner() {
        UUID userId = UUID.randomUUID();
        String code = urlService.convertToShortUrl("https://example.com/limit", userId, 5);

        int updated = urlService.updateLimit(code, userId, 25);

        assertEquals(25, updated);
    }
}
