package com.krikbuzz.live.summary.service;

import com.krikbuzz.live.summary.dto.InningsStatistics;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FallbackInningsSummaryGeneratorTest {

    private final FallbackInningsSummaryGenerator generator =
            new FallbackInningsSummaryGenerator();

    private InningsStatistics stats(
            int runs,
            int wickets,
            int legalBalls,
            Integer target
    ) {
        return new InningsStatistics(
                1L,
                "demo",
                1L,
                1,
                target == null ? 1 : 2,
                "India",
                "Australia",
                runs,
                wickets,
                legalBalls,
                legalBalls + 2L,
                12,
                5,
                8,
                "Virat Kohli",
                72,
                45,
                "Mitchell Starc",
                2,
                28,
                24,
                target,
                Instant.now()
        );
    }

    @Test
    void shouldGenerateExactlyThreeHighlights() {
        List<String> result =
                generator.generate(stats(185, 4, 120, null));

        assertEquals(3, result.size());

        assertTrue(result.stream().allMatch(
                text -> !text.isBlank() && text.length() <= 500
        ));
    }

    @Test
    void shouldCalculateCorrectFirstInningsScore() {
        String score = generator.generate(
                stats(185, 4, 120, null)
        ).get(0);

        assertTrue(score.contains("185/4"));
        assertTrue(score.contains("20.0 overs"));
        assertTrue(score.contains("9.25"));
        assertTrue(score.contains("186 runs to win"));
    }

    @Test
    void shouldCalculatePartialOverCorrectly() {
        InningsStatistics statistics =
                stats(100, 3, 63, null);

        assertEquals("10.3", statistics.overs());
        assertEquals(100 * 6.0 / 63,
                statistics.runRate(), 0.0001);
        assertEquals("9.52",
                statistics.formattedRunRate());
    }

    @Test
    void shouldHandleZeroLegalBalls() {
        InningsStatistics statistics =
                stats(0, 0, 0, null);

        assertEquals("0.0", statistics.overs());
        assertEquals(0.0, statistics.runRate());
        assertEquals("0.00",
                statistics.formattedRunRate());
    }

    @Test
    void shouldIdentifySuccessfulChase() {
        String score = generator.generate(
                stats(186, 4, 115, 186)
        ).get(0);

        assertTrue(score.contains(
                "successfully chased the target of 186"
        ));
    }

    @Test
    void shouldIdentifyTargetExceeded() {
        String score = generator.generate(
                stats(190, 4, 115, 186)
        ).get(0);

        assertTrue(score.contains("successfully chased"));
    }

    @Test
    void shouldIdentifyTiedScores() {
        String score = generator.generate(
                stats(185, 6, 120, 186)
        ).get(0);

        assertTrue(score.contains(
                "Both teams finished with equal scores"
        ));
    }

    @Test
    void shouldIdentifyUnsuccessfulChase() {
        String score = generator.generate(
                stats(170, 8, 120, 186)
        ).get(0);

        assertTrue(score.contains(
                "16 runs short of the target"
        ));
    }

    @Test
    void shouldIncludeAccurateBattingStatistics() {
        String batting = generator.generate(
                stats(185, 4, 120, null)
        ).get(1);

        assertTrue(batting.contains("Virat Kohli"));
        assertTrue(batting.contains("72 runs from 45 balls"));
        assertTrue(batting.contains("12 fours"));
        assertTrue(batting.contains("5 sixes"));
    }

    @Test
    void shouldIncludeAccurateBowlingStatistics() {
        String bowling = generator.generate(
                stats(185, 4, 120, null)
        ).get(2);

        assertTrue(bowling.contains("Mitchell Starc"));
        assertTrue(bowling.contains("2 wickets"));
        assertTrue(bowling.contains("28 runs"));
        assertTrue(bowling.contains("4.0 overs"));
        assertTrue(bowling.contains("8 extras"));
    }

    @Test
    void shouldHandleMissingPlayerStatistics() {
        InningsStatistics statistics =
                new InningsStatistics(
                        1L, "demo", 1L, 1, 1,
                        "India", "Australia",
                        0, 0, 0,
                        0, 0, 0, 0,
                        null, 0, 0,
                        null, 0, 0, 0,
                        null, Instant.now()
                );

        List<String> result = generator.generate(statistics);

        assertEquals(3, result.size());
        assertTrue(result.get(1).contains("0 fours"));
        assertTrue(result.get(2).contains("0 extras"));
        assertFalse(result.stream().anyMatch(
                text -> text.contains("null")
        ));
    }

    @Test
    void shouldHandleWicketlessInnings() {
        InningsStatistics statistics =
                new InningsStatistics(
                        1L, "demo", 1L, 1, 1,
                        "India", "Australia",
                        150, 0, 120,
                        120, 10, 5, 0,
                        "Virat Kohli", 80, 60,
                        "Mitchell Starc", 0, 20, 24,
                        null, Instant.now()
                );

        assertTrue(generator.generate(statistics)
                .get(2)
                .contains("without taking a wicket"));
    }
}
