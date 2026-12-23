package com.krikbuzz.live.match.dto;

public record MatchResponse(
        String id,
        String teamA,
        String teamB,
        String status,
        int oversPerInnings,
        long lastSeq,
        int cycleNumber,
        int innings,
        String battingTeam,
        String bowlingTeam,
        int runs,
        int wickets,
        int legalBalls,
        String overs,
        double runRate,
        Integer target,
        String striker,
        String nonStriker,
        String bowler
) {
}