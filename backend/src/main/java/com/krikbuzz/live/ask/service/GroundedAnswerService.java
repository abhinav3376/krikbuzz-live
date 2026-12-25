package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ask.dto.AskIntent;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;
import com.krikbuzz.live.ask.dto.MatchAggregateStats;
import com.krikbuzz.live.ask.dto.PlayerMatchStats;

import com.krikbuzz.live.ask.repository.AskStatisticsRepository;
import com.krikbuzz.live.ask.repository.RecentDeliveryRepository;

import com.krikbuzz.live.match.dto.BallResponse;
import com.krikbuzz.live.match.dto.MatchResponse;
import com.krikbuzz.live.match.service.MatchQueryService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GroundedAnswerService {

    private static final String UNSUPPORTED_ANSWER =
            "I can only answer questions supported by the recorded "
                    + "data for this live match. Please ask about "
                    + "scores, players, wickets, overs, run rates "
                    + "or recent deliveries.";

    private final MatchQueryService matchQueryService;

    private final AskStatisticsRepository statisticsRepository;

    private final RecentDeliveryRepository recentDeliveryRepository;

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public String answer(
            String matchId,
            ClassifiedQuestion question
    ) {

        MatchResponse match = matchQueryService.getMatches()
                .stream()
                .filter(item -> item.id().equals(matchId))
                .findFirst()
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Match not found"
                        )
                );

        if (question.intent() == AskIntent.UNSUPPORTED) {

            return UNSUPPORTED_ANSWER;
        }

        Optional<Long> activeCycle =
                statisticsRepository.findActiveCycleId(matchId);

        if (activeCycle.isEmpty() || match.innings() == 0) {

            return "There is no active innings for this match yet.";
        }

        long cycleId = activeCycle.get();

        String result = switch (question.intent()) {

            case CURRENT_SCORE -> currentScore(match);

            case CURRENT_RUN_RATE ->
                    "The current run rate for "
                            + match.battingTeam()
                            + " is "
                            + decimal(match.runRate())
                            + " runs per over.";

            case CURRENT_WICKETS ->
                    match.battingTeam()
                            + " has lost "
                            + match.wickets()
                            + " wickets in the current innings.";

            case CURRENT_OVERS ->
                    match.battingTeam()
                            + " has faced "
                            + match.overs()
                            + " overs ("
                            + match.legalBalls()
                            + " legal deliveries).";

            case BATTING_TEAM ->
                    match.battingTeam()
                            + " is currently batting.";

            case BOWLING_TEAM ->
                    match.bowlingTeam()
                            + " is currently bowling.";

            case CURRENT_BATTERS -> currentBatters(match);

            case CURRENT_BOWLER -> currentBowler(match);

            case TOP_BATTER ->
                    topBatter(matchId, cycleId);

            case TOP_BOWLER ->
                    topBowler(matchId, cycleId);

            case PLAYER_RUNS,
                 PLAYER_WICKETS,
                 PLAYER_BATTING_STATS,
                 PLAYER_BOWLING_STATS ->
                    playerAnswer(matchId, cycleId, question);

            case MATCH_BOUNDARIES ->
                    boundaries(matchId, cycleId);

            case MATCH_EXTRAS ->
                    extras(matchId, cycleId);

            case LAST_BALL ->
                    lastBall(matchId, cycleId);

            case LAST_OVER ->
                    lastOver(matchId, cycleId);

            case TARGET -> target(match);

            case RUNS_REQUIRED -> runsRequired(match);

            case BALLS_REMAINING ->
                    match.battingTeam()
                            + " has "
                            + remainingBalls(match)
                            + " legal deliveries remaining "
                            + "under the innings limit.";

            case REQUIRED_RUN_RATE ->
                    requiredRunRate(match);

            case INNINGS_SUMMARY ->
                    inningsSummary(match);

            case UNSUPPORTED ->
                    UNSUPPORTED_ANSWER;
        };

        return result
                + " (Match cycle "
                + match.cycleNumber()
                + ", as of delivery sequence "
                + match.lastSeq()
                + ".)";
    }

    private String currentScore(MatchResponse match) {

        return match.battingTeam()
                + " is "
                + match.runs()
                + "/"
                + match.wickets()
                + " after "
                + match.overs()
                + " overs.";
    }

    private String currentBatters(MatchResponse match) {

        if (match.striker() == null
                || match.nonStriker() == null) {

            return "The current batting pair has not "
                    + "been initialized yet.";
        }

        return match.striker()
                + " is on strike, with "
                + match.nonStriker()
                + " at the non-striker's end.";
    }

    private String currentBowler(MatchResponse match) {

        if (match.bowler() == null) {

            return "The current bowler has not "
                    + "been initialized yet.";
        }

        return match.bowler()
                + " is the currently recorded bowler.";
    }

    private String topBatter(
            String matchId,
            long cycleId
    ) {

        List<PlayerMatchStats> players =
                statisticsRepository.findPlayerStatistics(
                        matchId,
                        cycleId
                );

        List<PlayerMatchStats> participants =
                players.stream()
                        .filter(player ->
                                player.deliveriesFaced() > 0
                        )
                        .toList();

        if (participants.isEmpty()) {

            return "No batting deliveries have "
                    + "been recorded in this match cycle yet.";
        }

        long highestRuns = participants.stream()
                .mapToLong(PlayerMatchStats::runs)
                .max()
                .orElse(0);

        String names = tiedPlayerNames(
                participants,
                PlayerMatchStats::runs,
                highestRuns
        );

        return "Highest run scorer(s): "
                + names
                + " with "
                + highestRuns
                + " runs each in the current match cycle.";
    }

    private String topBowler(
            String matchId,
            long cycleId
    ) {

        List<PlayerMatchStats> players =
                statisticsRepository.findPlayerStatistics(
                        matchId,
                        cycleId
                );

        List<PlayerMatchStats> participants =
                players.stream()
                        .filter(player ->
                                player.deliveriesBowled() > 0
                        )
                        .toList();

        long highestWickets = participants.stream()
                .mapToLong(PlayerMatchStats::wickets)
                .max()
                .orElse(0);

        if (highestWickets == 0) {

            return "No bowler has taken a wicket "
                    + "in the current match cycle yet.";
        }

        String names = tiedPlayerNames(
                participants,
                PlayerMatchStats::wickets,
                highestWickets
        );

        return "Highest wicket taker(s): "
                + names
                + " with "
                + highestWickets
                + " wickets each in the current match cycle.";
    }

    private String tiedPlayerNames(
            List<PlayerMatchStats> players,
            ToLongFunction<PlayerMatchStats> statistic,
            long highestValue
    ) {

        return players.stream()
                .filter(player ->
                        statistic.applyAsLong(player)
                                == highestValue
                )
                .map(PlayerMatchStats::playerName)
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private String playerAnswer(
            String matchId,
            long cycleId,
            ClassifiedQuestion question
    ) {

        List<PlayerMatchStats> matches =
                statisticsRepository.findPlayerStatistics(
                                matchId,
                                cycleId
                        )
                        .stream()
                        .filter(player ->
                                player.playerName()
                                        .equalsIgnoreCase(
                                                question.playerName()
                                        )
                        )
                        .toList();

        if (matches.size() != 1) {

            return "I could not uniquely identify "
                    + "that player in this match.";
        }

        PlayerMatchStats player = matches.getFirst();

        return switch (question.intent()) {

            case PLAYER_RUNS ->

                    player.deliveriesFaced() == 0

                            ? player.playerName()
                              + " has not faced a delivery "
                              + "in this match cycle yet."

                            : player.playerName()
                              + " has scored "
                              + player.runs()
                              + " runs in the current match cycle.";

            case PLAYER_WICKETS ->

                    player.deliveriesBowled() == 0

                            ? player.playerName()
                              + " has not bowled in this "
                              + "match cycle yet."

                            : player.playerName()
                              + " has taken "
                              + player.wickets()
                              + " wickets in the current match cycle.";

            case PLAYER_BATTING_STATS ->
                    battingStats(player);

            case PLAYER_BOWLING_STATS ->
                    bowlingStats(player);

            default -> UNSUPPORTED_ANSWER;
        };
    }

    private String battingStats(PlayerMatchStats player) {

        if (player.deliveriesFaced() == 0) {

            return player.playerName()
                    + " has not faced a delivery "
                    + "in this match cycle yet.";
        }

        String strikeRate = player.ballsFaced() == 0
                ? "not available yet"
                : decimal(player.strikeRate());

        return player.playerName()
                + " has scored "
                + player.runs()
                + " runs from "
                + player.ballsFaced()
                + " balls, with "
                + player.fours()
                + " fours and "
                + player.sixes()
                + " sixes. Strike rate: "
                + strikeRate
                + ".";
    }

    private String bowlingStats(PlayerMatchStats player) {

        if (player.deliveriesBowled() == 0) {

            return player.playerName()
                    + " has not bowled in this match cycle yet.";
        }

        String economy = player.legalBallsBowled() == 0
                ? "not available yet"
                : decimal(player.economyRate());

        return player.playerName()
                + " has taken "
                + player.wickets()
                + " wickets for "
                + player.runsConceded()
                + " runs in "
                + player.bowlingOvers()
                + " overs. Economy rate: "
                + economy
                + ".";
    }

    private String boundaries(
            String matchId,
            long cycleId
    ) {

        MatchAggregateStats stats =
                statisticsRepository.findMatchStatistics(
                        matchId,
                        cycleId
                );

        return "There have been "
                + stats.totalBoundaries()
                + " boundaries in the current match cycle: "
                + stats.fours()
                + " fours and "
                + stats.sixes()
                + " sixes.";
    }

    private String extras(
            String matchId,
            long cycleId
    ) {

        MatchAggregateStats stats =
                statisticsRepository.findMatchStatistics(
                        matchId,
                        cycleId
                );

        return "There have been "
                + stats.totalExtras()
                + " extra runs in the current match cycle: "
                + stats.wides()
                + " wide runs, "
                + stats.noBalls()
                + " no-ball runs, "
                + stats.byes()
                + " byes and "
                + stats.legByes()
                + " leg byes.";
    }

    private String lastBall(
            String matchId,
            long cycleId
    ) {

        Optional<Long> latestSequence =
                recentDeliveryRepository.findLatestBallSequence(
                        matchId,
                        cycleId
                );

        if (latestSequence.isEmpty()) {

            return "No deliveries have been recorded "
                    + "in this match cycle yet.";
        }

        long sequence = latestSequence.get();

        List<BallResponse> balls =
                matchQueryService.getBallBatch(
                        matchId,
                        sequence - 1,
                        1
                );

        if (balls.isEmpty()
                || balls.getFirst().seq() != sequence) {

            return "The latest delivery details "
                    + "are currently unavailable.";
        }

        BallResponse ball = balls.getFirst();

        String outcome = ball.isWicket()

                ? "Wicket! "
                  + ball.dismissedPlayer()
                  + " was dismissed."

                : ball.batter()
                  + " scored "
                  + ball.batterRuns()
                  + " batter runs.";

        if (ball.extraRuns() > 0) {

            outcome += " Extras: "
                    + ball.extraRuns()
                    + " ("
                    + ball.extraType()
                    + ").";
        }

        return "On the latest delivery, "
                + ball.bowler()
                + " bowled to "
                + ball.batter()
                + ". "
                + outcome
                + " Score after delivery: "
                + ball.scoreAfter()
                + "/"
                + ball.wicketsAfter()
                + " ("
                + ball.overs()
                + " overs).";
    }

    private String lastOver(
            String matchId,
            long cycleId
    ) {

        return recentDeliveryRepository
                .findLastCompletedOver(matchId, cycleId)
                .map(over ->

                        "In the last completed over, "
                                + over.battingTeam()
                                + " scored "
                                + over.runs()
                                + " runs and lost "
                                + over.wickets()
                                + " wickets. This was over "
                                + over.over()
                                + " of innings "
                                + over.innings()
                                + "."
                )
                .orElse(
                        "No six-ball over has been "
                                + "completed in this match cycle yet."
                );
    }

    private String target(MatchResponse match) {

        if (match.target() == null) {

            return "The target has not been established yet. "
                    + "It will be available in the second innings.";
        }

        return match.battingTeam()
                + " has a target of "
                + match.target()
                + " runs to win.";
    }

    private String runsRequired(MatchResponse match) {

        if (match.target() == null) {

            return "The chase has not started yet, "
                    + "so the required runs are not available.";
        }

        int required = Math.max(
                0,
                match.target() - match.runs()
        );

        return match.battingTeam()
                + " needs "
                + required
                + " runs from "
                + remainingBalls(match)
                + " remaining legal deliveries to win.";
    }

    private String requiredRunRate(MatchResponse match) {

        if (match.target() == null) {

            return "The required run rate is only "
                    + "available during the chase.";
        }

        int remaining = remainingBalls(match);

        int required = Math.max(
                0,
                match.target() - match.runs()
        );

        if (required == 0) {

            return "The target has already been reached.";
        }

        if (remaining == 0) {

            return "No legal deliveries remain.";
        }

        double rate = required * 6.0 / remaining;

        return match.battingTeam()
                + " requires "
                + decimal(rate)
                + " runs per over to reach the target.";
    }

    private String inningsSummary(MatchResponse match) {

        String summary = currentScore(match)

                + " Current run rate: "
                + decimal(match.runRate())
                + ". Wickets remaining: "
                + Math.max(0, 10 - match.wickets())
                + ". Legal deliveries remaining: "
                + remainingBalls(match)
                + ".";

        if (match.target() != null) {

            summary += " " + runsRequired(match);
        }

        return summary;
    }

    private int remainingBalls(MatchResponse match) {

        return Math.max(
                0,
                match.oversPerInnings() * 6
                        - match.legalBalls()
        );
    }

    private String decimal(double value) {

        return String.format(
                Locale.ROOT,
                "%.2f",
                value
        );
    }
}