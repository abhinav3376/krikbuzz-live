package com.krikbuzz.live.prediction.service;

import com.krikbuzz.live.prediction.entity.PredictionBucket;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class PredictionScoringEngine {

    public int calculatePoints(
            PredictionBucket predictedBucket,
            int actualRuns
    ) {
        Objects.requireNonNull(predictedBucket);

        PredictionBucket actualBucket =
                PredictionBucket.fromRuns(actualRuns);

        int difference = Math.abs(
                predictedBucket.getRank()
                        - actualBucket.getRank()
        );

        return switch (difference) {
            case 0 -> 10;
            case 1 -> 3;
            default -> 0;
        };
    }
}