package com.krikbuzz.live.ask.dto;

public record OverMatchStats(

        int innings,

        int over,

        int runs,

        int wickets,

        int legalBalls,

        String battingTeam

) {
}