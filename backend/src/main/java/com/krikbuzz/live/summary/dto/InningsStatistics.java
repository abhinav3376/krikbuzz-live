package com.krikbuzz.live.summary.dto;

import java.time.Instant;
import java.util.Locale;

public record InningsStatistics(
        Long inningsId,
        String matchId,
        Long cycleId,
        int cycleNumber,
        int inningsNumber,
        String battingTeam,
        String bowlingTeam,
        int runs,
        int wickets,
        int legalBalls,
        long totalDeliveries,
        long fours,
        long sixes,
        long extras,
        String topBatter,
        long topBatterRuns,
        long topBatterBalls,
        String topBowler,
        long topBowlerWickets,
        long topBowlerRunsConceded,
        long topBowlerLegalBalls,
        Integer target,
        Instant completedAt
) {

    public String overs() {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public double runRate() {
        return legalBalls == 0
                ? 0.0
                : runs * 6.0 / legalBalls;
    }

    public String formattedRunRate() {
        return String.format(
                Locale.ROOT,
                "%.2f",
                runRate()
        );
    }

    public boolean targetReached() {
        return target != null && runs >= target;
    }
}