package com.krikbuzz.live.match.scoring;

public record ScoringResult(
        int runs,
        int wickets,
        int legalBalls,
        int overRuns,
        int overLegalBalls,
        int overWickets,
        boolean overComplete,
        boolean inningsComplete,
        boolean targetReached,
        boolean rotateStrike
) {

    public String overs() {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public double runRate() {
        return legalBalls == 0
                ? 0.0
                : runs * 6.0 / legalBalls;
    }
}