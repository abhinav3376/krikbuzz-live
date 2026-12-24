package com.krikbuzz.live.prediction.dto;

import com.krikbuzz.live.prediction.entity.Prediction;
import com.krikbuzz.live.prediction.entity.PredictionStatus;

import java.time.Instant;

public record PredictionResponse(

        Long id,
        String matchId,
        int cycleNumber,
        int innings,
        int over,
        String bucket,
        PredictionStatus status,
        int points,
        Instant createdAt,
        Instant scoredAt

) {

    public static PredictionResponse from(
            Prediction prediction,
            String matchId,
            int cycleNumber,
            int innings,
            int over
    ) {
        return new PredictionResponse(
                prediction.getId(),
                matchId,
                cycleNumber,
                innings,
                over,
                prediction.getBucket().getValue(),
                prediction.getStatus(),
                prediction.getPoints(),
                prediction.getCreatedAt(),
                prediction.getScoredAt()
        );
    }
}