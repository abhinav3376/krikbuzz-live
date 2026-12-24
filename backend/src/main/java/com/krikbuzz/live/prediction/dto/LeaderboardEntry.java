package com.krikbuzz.live.prediction.dto;

public record LeaderboardEntry(
        long rank,
        Long userId,
        String name,
        long totalPoints,
        long totalPredictions,
        long correctPredictions,
        long nearPredictions
) {
}