package com.krikbuzz.live.match.scoring;

import com.krikbuzz.live.match.entity.ExtraType;

import java.util.Objects;

public record DeliveryOutcome(
        int batterRuns,
        int extraRuns,
        ExtraType extraType,
        boolean wicket
) {

    public DeliveryOutcome {
        Objects.requireNonNull(extraType);

        if (batterRuns < 0 || extraRuns < 0) {
            throw new IllegalArgumentException("Runs cannot be negative");
        }

        if (extraType == ExtraType.NONE && extraRuns != 0) {
            throw new IllegalArgumentException("Unexpected extras");
        }

        if (extraType != ExtraType.NONE && extraRuns == 0) {
            throw new IllegalArgumentException("Extras must be positive");
        }

        if ((extraType == ExtraType.WIDE
                || extraType == ExtraType.BYE
                || extraType == ExtraType.LEG_BYE)
                && batterRuns != 0) {
            throw new IllegalArgumentException("Invalid batter runs");
        }

        if (wicket && (extraType != ExtraType.NONE
                || batterRuns != 0)) {
            throw new IllegalArgumentException(
                    "Unsupported dismissal outcome");
        }

        Math.addExact(batterRuns, extraRuns);
    }

    public int totalRuns() {
        return batterRuns + extraRuns;
    }

    public boolean isLegal() {
        return extraType != ExtraType.WIDE
                && extraType != ExtraType.NO_BALL;
    }

    public int runningRuns() {
        return switch (extraType) {
            case NONE -> batterRuns;
            case WIDE -> extraRuns - 1;
            case NO_BALL -> batterRuns + extraRuns - 1;
            case BYE, LEG_BYE -> extraRuns;
        };
    }

    public boolean shouldRotateStrike() {
        return runningRuns() % 2 != 0;
    }
}