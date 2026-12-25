package com.krikbuzz.live.ask.dto;

public record PlayerMatchStats(

        String playerName,

        long runs,

        long ballsFaced,

        long fours,

        long sixes,

        long wickets,

        long legalBallsBowled,

        long runsConceded,

        long deliveriesFaced,

        long deliveriesBowled

) {

    public double strikeRate() {

        return ballsFaced == 0
                ? 0.0
                : runs * 100.0 / ballsFaced;
    }

    public double economyRate() {

        return legalBallsBowled == 0
                ? 0.0
                : runsConceded * 6.0 / legalBallsBowled;
    }

    public String bowlingOvers() {

        return (legalBallsBowled / 6)
                + "." + (legalBallsBowled % 6);
    }
}