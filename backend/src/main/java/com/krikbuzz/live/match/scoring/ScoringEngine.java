package com.krikbuzz.live.match.scoring;

import java.util.Objects;

public final class ScoringEngine {

    public ScoringResult calculate(
            int runs,
            int wickets,
            int legalBalls,
            int overRuns,
            int overLegalBalls,
            int overWickets,
            int oversPerInnings,
            Integer target,
            DeliveryOutcome delivery
    ) {

        Objects.requireNonNull(delivery);

        if (oversPerInnings <= 0
                || runs < 0
                || wickets < 0
                || wickets >= 10
                || legalBalls < 0
                || overRuns < 0
                || overLegalBalls < 0
                || overLegalBalls >= 6
                || overWickets < 0
                || overWickets > wickets
                || overRuns > runs
                || legalBalls % 6 != overLegalBalls
                || (target != null && target <= 0)) {
            throw new IllegalArgumentException("Invalid scoring state");
        }

        int maximumBalls = Math.multiplyExact(oversPerInnings, 6);

        if (legalBalls >= maximumBalls
                || (target != null && runs >= target)) {
            throw new IllegalStateException("Innings already completed");
        }

        int deliveryRuns = delivery.totalRuns();
        int legalIncrement = delivery.isLegal() ? 1 : 0;
        int wicketIncrement = delivery.wicket() ? 1 : 0;

        int newRuns = Math.addExact(runs, deliveryRuns);
        int newWickets = wickets + wicketIncrement;
        int newLegalBalls = legalBalls + legalIncrement;

        int newOverRuns = Math.addExact(overRuns, deliveryRuns);
        int newOverLegalBalls = overLegalBalls + legalIncrement;
        int newOverWickets = overWickets + wicketIncrement;

        boolean overComplete = newOverLegalBalls == 6;

        boolean targetReached = target != null
                && newRuns >= target;

        boolean inningsComplete = newWickets == 10
                || newLegalBalls == maximumBalls
                || targetReached;

        boolean rotateStrike = !inningsComplete
                && (delivery.shouldRotateStrike() ^ overComplete);

        return new ScoringResult(
                newRuns,
                newWickets,
                newLegalBalls,
                newOverRuns,
                newOverLegalBalls,
                newOverWickets,
                overComplete,
                inningsComplete,
                targetReached,
                rotateStrike
        );
    }
}