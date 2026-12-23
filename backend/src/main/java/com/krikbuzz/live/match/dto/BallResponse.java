package com.krikbuzz.live.match.dto;

import java.time.Instant;

public record BallResponse(
        String type,
        String matchId,
        long seq,
        int cycleNumber,
        int innings,
        int over,
        int deliveryNumber,
        String batter,
        String bowler,
        int batterRuns,
        int extraRuns,
        int totalRuns,
        String extraType,
        boolean isLegal,
        boolean isWicket,
        String dismissedPlayer,
        int scoreAfter,
        int wicketsAfter,
        int legalBallsAfter,
        String overs,
        double runRate,
        Instant createdAt
) {
}