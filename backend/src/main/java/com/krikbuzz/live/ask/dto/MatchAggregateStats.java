package com.krikbuzz.live.ask.dto;

public record MatchAggregateStats(

        long totalDeliveries,

        long legalDeliveries,

        long totalRuns,

        long totalWickets,

        long fours,

        long sixes,

        long totalExtras,

        long wides,

        long noBalls,

        long byes,

        long legByes

) {

    public long totalBoundaries() {

        return fours + sixes;
    }
}