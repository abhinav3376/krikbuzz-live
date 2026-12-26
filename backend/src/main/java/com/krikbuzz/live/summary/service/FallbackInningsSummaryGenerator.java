package com.krikbuzz.live.summary.service;

import com.krikbuzz.live.summary.dto.InningsStatistics;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class FallbackInningsSummaryGenerator {

    public List<String> generate(InningsStatistics stats) {

        Objects.requireNonNull(stats);

        return List.of(
                generateScoreHighlight(stats),
                generateBattingHighlight(stats),
                generateBowlingHighlight(stats)
        );
    }

    private String generateScoreHighlight(
            InningsStatistics stats
    ) {

        String score = stats.battingTeam()
                + " finished on "
                + stats.runs()
                + "/"
                + stats.wickets()
                + " in "
                + stats.overs()
                + " overs at a run rate of "
                + stats.formattedRunRate()
                + ".";

        if (stats.target() == null) {

            return score
                    + " "
                    + stats.bowlingTeam()
                    + " need "
                    + (stats.runs() + 1)
                    + " runs to win.";
        }

        if (stats.targetReached()) {

            return score
                    + " "
                    + stats.battingTeam()
                    + " successfully chased the target of "
                    + stats.target()
                    + ".";
        }

        if (stats.runs() == stats.target() - 1) {

            return score
                    + " Both teams finished with equal scores.";
        }

        return score
                + " "
                + stats.battingTeam()
                + " finished "
                + (stats.target() - stats.runs())
                + " runs short of the target.";
    }

    private String generateBattingHighlight(
            InningsStatistics stats
    ) {

        String boundaries = "The innings included "
                + stats.fours()
                + " fours and "
                + stats.sixes()
                + " sixes.";

        if (stats.topBatter() == null) {
            return boundaries;
        }

        return stats.topBatter()
                + " was the leading run-scorer with "
                + stats.topBatterRuns()
                + " runs from "
                + stats.topBatterBalls()
                + " balls. "
                + boundaries;
    }

    private String generateBowlingHighlight(
            InningsStatistics stats
    ) {

        String extras = stats.bowlingTeam()
                + " conceded "
                + stats.extras()
                + " extras.";

        if (stats.topBowler() == null) {
            return extras;
        }

        if (stats.topBowlerWickets() == 0) {

            return stats.bowlingTeam()
                    + " finished the innings without taking a wicket. "
                    + extras;
        }

        String overs = (stats.topBowlerLegalBalls() / 6)
                + "."
                + (stats.topBowlerLegalBalls() % 6);

        return stats.topBowler()
                + " led the bowling attack with "
                + stats.topBowlerWickets()
                + (stats.topBowlerWickets() == 1
                ? " wicket"
                : " wickets")
                + " for "
                + stats.topBowlerRunsConceded()
                + " runs in "
                + overs
                + " overs. "
                + extras;
    }
}