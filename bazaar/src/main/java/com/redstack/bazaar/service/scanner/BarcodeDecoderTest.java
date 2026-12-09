package com.redstack.bazaar.service.scanner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BarcodeSequenceDecoderTest {

    private final SequenceDecoder decoder = new BarcodeSequenceDecoder();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "aa|1",
            "abbcc|2,6",
            "dz_a_aazzaaa|28,53,1",
            "a_|0",
            "abcdabcdab|2,7,7",
            "abcdabcdab_|2,7,7,0",
            "zdaaaaaaaabaaaaaaaabaaaaaaaabbaa|34",
            "za_a_a_a_a_a_a_a_a_a_a_a_a_azaaa|40,1"
    })
    void decodesPdfExamples(String input, String expected) {
        List<Integer> expectedList = Arrays.stream(expected.split(","))
                .map(Integer::valueOf)
                .toList();
        assertEquals(expectedList, decoder.decode(input));
    }

    @Test
    void emptyInputReturnsEmptyList() {
        assertEquals(List.of(), decoder.decode(""));
    }

    @Test
    void endingMidBoxSumsWhatItHas() {
        // count 3 but only 1 reading (a = 1)
        assertEquals(List.of(1), decoder.decode("ca"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "a1", "ab c", "zA", "z", "bz", "azz", "a-"})
    void invalidInputThrows(String input) {
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(input));
    }

    @Test
    void nullInputThrows() {
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(null));
    }
}