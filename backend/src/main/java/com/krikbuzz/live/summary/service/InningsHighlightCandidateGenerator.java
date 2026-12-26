package com.krikbuzz.live.summary.service;

import com.krikbuzz.live.summary.dto.InningsHighlightCandidate;
import com.krikbuzz.live.summary.dto.InningsStatistics;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class InningsHighlightCandidateGenerator {

    private final FallbackInningsSummaryGenerator fallbackGenerator;

    public List<InningsHighlightCandidate> generate(
            InningsStatistics stats
    ) {

        Objects.requireNonNull(stats);

        List<InningsHighlightCandidate> candidates =
                new ArrayList<>();

        List<String> fallback =
                fallbackGenerator.generate(stats);

        candidates.add(
                new InningsHighlightCandidate(
                        "SCORE",
                        fallback.get(0)
                )
        );

        candidates.add(
                new InningsHighlightCandidate(
                        "BATTING",
                        fallback.get(1)
                )
        );

        candidates.add(
                new InningsHighlightCandidate(
                        "BOWLING",
                        fallback.get(2)
                )
        );

        long boundaryRuns =
                stats.fours() * 4 + stats.sixes() * 6;

        if (boundaryRuns > 0 && stats.runs() > 0) {

            double percentage =
                    boundaryRuns * 100.0 / stats.runs();

            candidates.add(
                    new InningsHighlightCandidate(
                            "BOUNDARIES",
                            stats.battingTeam()
                                    + " scored "
                                    + boundaryRuns
                                    + " runs through "
                                    + stats.fours()
                                    + " fours and "
                                    + stats.sixes()
                                    + " sixes, accounting for "
                                    + format(percentage)
                                    + "% of the innings total."
                    )
            );
        }

        if (stats.topBatter() != null
                && stats.topBatterBalls() > 0
                && stats.runs() > 0) {

            double strikeRate =
                    stats.topBatterRuns() * 100.0
                            / stats.topBatterBalls();

            double contribution =
                    stats.topBatterRuns() * 100.0
                            / stats.runs();

            candidates.add(
                    new InningsHighlightCandidate(
                            "BATTER_IMPACT",
                            stats.topBatter()
                                    + " contributed "
                                    + stats.topBatterRuns()
                                    + " runs at a strike rate of "
                                    + format(strikeRate)
                                    + ", accounting for "
                                    + format(contribution)
                                    + "% of the innings total."
                    )
            );
        }

        if (stats.topBowler() != null
                && stats.topBowlerLegalBalls() > 0) {

            double economy =
                    stats.topBowlerRunsConceded() * 6.0
                            / stats.topBowlerLegalBalls();

            candidates.add(
                    new InningsHighlightCandidate(
                            "BOWLER_IMPACT",
                            stats.topBowler()
                                    + " took "
                                    + stats.topBowlerWickets()
                                    + (stats.topBowlerWickets() == 1
                                    ? " wicket"
                                    : " wickets")
                                    + " at an economy rate of "
                                    + format(economy)
                                    + " runs per over."
                    )
            );
        }

        if (stats.extras() > 0 && stats.runs() > 0) {

            double percentage =
                    stats.extras() * 100.0 / stats.runs();

            candidates.add(
                    new InningsHighlightCandidate(
                            "EXTRAS",
                            stats.bowlingTeam()
                                    + " conceded "
                                    + stats.extras()
                                    + " extras, accounting for "
                                    + format(percentage)
                                    + "% of the innings total."
                    )
            );
        }

        return List.copyOf(candidates);
    }

    private String format(double value) {

        return String.format(
                Locale.ROOT,
                "%.2f",
                value
        );
    }
}