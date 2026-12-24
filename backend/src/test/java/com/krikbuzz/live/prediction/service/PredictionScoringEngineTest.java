package com.krikbuzz.live.prediction.service;

import com.krikbuzz.live.prediction.entity.PredictionBucket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class PredictionScoringEngineTest {

    private final PredictionScoringEngine engine =
            new PredictionScoringEngine();

    @ParameterizedTest
    @CsvSource({
            "LOW, 0, 10",
            "LOW, 5, 10",
            "LOW, 6, 3",
            "LOW, 10, 3",
            "LOW, 11, 0",
            "MEDIUM, 0, 3",
            "MEDIUM, 5, 3",
            "MEDIUM, 6, 10",
            "MEDIUM, 10, 10",
            "MEDIUM, 11, 3",
            "HIGH, 0, 0",
            "HIGH, 5, 0",
            "HIGH, 6, 3",
            "HIGH, 10, 3",
            "HIGH, 11, 10",
            "HIGH, 36, 10",
            "HIGH, 100, 10"
    })
    void shouldCalculateCorrectPoints(
            PredictionBucket bucket,
            int actualRuns,
            int expectedPoints
    ) {
        assertEquals(
                expectedPoints,
                engine.calculatePoints(bucket, actualRuns)
        );
    }

    @Test
    void shouldRejectNegativeRuns() {
        assertThrows(
                IllegalArgumentException.class,
                () -> engine.calculatePoints(
                        PredictionBucket.LOW, -1
                )
        );
    }

    @Test
    void shouldRejectNullBucket() {
        assertThrows(
                NullPointerException.class,
                () -> engine.calculatePoints(null, 5)
        );
    }
}