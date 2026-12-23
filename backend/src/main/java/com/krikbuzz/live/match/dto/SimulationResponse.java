package com.krikbuzz.live.match.dto;

import com.krikbuzz.live.match.entity.Ball;

public record SimulationResponse(
        String matchId,
        long seq,
        int batterRuns,
        int extraRuns,
        int totalRuns,
        String extraType,
        boolean isLegal,
        boolean isWicket,
        int scoreAfter,
        int wicketsAfter,
        int legalBallsAfter
) {

    public static SimulationResponse from(Ball ball) {

        return new SimulationResponse(
                ball.getMatchId(),
                ball.getSeq(),
                ball.getBatterRuns(),
                ball.getExtraRuns(),
                ball.getTotalRuns(),
                ball.getExtraType().name(),
                ball.isLegal(),
                ball.isWicket(),
                ball.getScoreAfter(),
                ball.getWicketsAfter(),
                ball.getLegalBallsAfter()
        );
    }
}