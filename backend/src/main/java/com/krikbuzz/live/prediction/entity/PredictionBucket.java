package com.krikbuzz.live.prediction.entity;

public enum PredictionBucket {

    LOW("0-5", 0),
    MEDIUM("6-10", 1),
    HIGH("11+", 2);

    private final String value;
    private final int rank;

    PredictionBucket(String value, int rank) {
        this.value = value;
        this.rank = rank;
    }

    public String getValue() {
        return value;
    }

    public int getRank() {
        return rank;
    }

    public static PredictionBucket fromValue(String value) {
        for (PredictionBucket bucket : values()) {
            if (bucket.value.equals(value)) {
                return bucket;
            }
        }

        throw new IllegalArgumentException(
                "Invalid prediction bucket"
        );
    }

    public static PredictionBucket fromRuns(int runs) {
        if (runs < 0) {
            throw new IllegalArgumentException(
                    "Runs cannot be negative"
            );
        }

        if (runs <= 5) {
            return LOW;
        }

        if (runs <= 10) {
            return MEDIUM;
        }

        return HIGH;
    }
}