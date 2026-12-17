package ru.service.slice.link.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BaseConversionTest {
    private final BaseConversion conversion = new BaseConversion();

    @Test
    void encodeDecode_roundTrip() {
        long id = 123456789L;
        String code = conversion.encode(id);
        assertEquals(id, conversion.decode(code));
    }

    @Test
    void encode_zero_returnsFirstAlphabetChar() {
        assertEquals("a", conversion.encode(0));
        assertEquals(0, conversion.decode("a"));
    }

    @Test
    void decode_invalidChar_throws() {
        assertThrows(IllegalArgumentException.class, () -> conversion.decode("!!!"));
    }
}
