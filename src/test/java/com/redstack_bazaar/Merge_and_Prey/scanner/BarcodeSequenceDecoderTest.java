package com.redstack_bazaar.Merge_and_Prey.scanner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BarcodeSequenceDecoderTest {
    private final SequenceDecoder decoder = new BarcodeSequenceDecoder();

    @ParameterizedTest
    @MethodSource("briefExamples")
    void decodesExamplesFromBrief(String input, List<Integer> expected) {
        assertEquals(expected, decoder.decode(input));
    }

    private static Stream<Arguments> briefExamples() {
        return Stream.of(
                Arguments.of("aa", List.of(1)),
                Arguments.of("abbcc", List.of(2, 6)),
                Arguments.of("dz_a_aazzaaa", List.of(28, 53, 1)),
                Arguments.of("a_", List.of(0)),
                Arguments.of("abcdabcdab", List.of(2, 7, 7)),
                Arguments.of("abcdabcdab_", List.of(2, 7, 7, 0)),
                Arguments.of("zdaaaaaaaabaaaaaaaabaaaaaaaabbaa", List.of(34)),
                Arguments.of("za_a_a_a_a_a_a_a_a_a_a_a_a_azaaa", List.of(40, 1))
        );
    }

    @Test
    void returnsNoBoxesForEmptyInput() {
        assertEquals(List.of(), decoder.decode(""));
    }

    @Test
    void rejectsInvalidCharacters() {
        assertThrows(IllegalArgumentException.class, () -> decoder.decode("abC"));
    }

    @Test
    void keepsCompletedReadingsWhenTheLastReadingIsIncomplete() {
        assertEquals(List.of(2), decoder.decode("bbz"));
    }
}
