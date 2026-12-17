package ru.service.slice.link.e2e;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.service.slice.link.config.AppConfig;
import ru.service.slice.link.entity.UserEntity;
import ru.service.slice.link.repository.UrlRepository;
import ru.service.slice.link.repository.UserRepository;
import ru.service.slice.link.service.AuthService;
import ru.service.slice.link.service.BaseConversion;
import ru.service.slice.link.service.UrlService;
import ru.service.slice.link.service.UserService;
import ru.service.slice.link.util.UrlValidator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class LinkLifecycleE2ETest {

    private AuthService authService;
    private UrlService urlService;

    @BeforeEach
    void setUp() {
        UserRepository userRepository = new UserRepository();
        UrlRepository urlRepository = new UrlRepository();
        AppConfig appConfig = new AppConfig();

        authService = new AuthService(new UserService(userRepository));
        urlService = new UrlService(urlRepository, new BaseConversion(), appConfig);
    }

    @Test
    void userCreatesEditsAndOpensLink() {
        // 1) Регистрация пользователя (как при первом shorten без сессии)
        UserEntity user = authService.register();
        assertNotNull(user.getId());

        // 2) Создание короткой ссылки (команда shorten)
        String longUrl = "https://example.com/e2e-page";
        String shortCode = urlService.convertToShortUrl(longUrl, user.getId(), 10);
        String shortUrl = "https://" + UrlValidator.SHORT_URL_PREFIX + shortCode;

        assertFalse(shortCode.isBlank());
        assertEquals(shortCode, UrlValidator.extractShortCode(shortUrl));

        // 3) Изменение лимита (команда edit -l 20)
        int newLimit = urlService.updateLimit(shortCode, user.getId(), 20);
        assertEquals(20, newLimit);

        // 4) Имитация перехода (команда open → getLongUrl)
        String resolved = urlService.getLongUrl(shortCode);
        assertEquals(longUrl, resolved);
    }
}
