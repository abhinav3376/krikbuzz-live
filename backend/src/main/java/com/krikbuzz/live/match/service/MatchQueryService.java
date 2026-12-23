package com.krikbuzz.live.match.service;

import com.krikbuzz.live.match.dto.*;
import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MatchQueryService {

    private static final int BATCH_SIZE = 500;

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final BallRepository ballRepository;
    private final PlayerRepository playerRepository;

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public List<MatchResponse> getMatches() {

        return matchRepository.findAll()
                .stream()
                .map(this::toMatchResponse)
                .toList();
    }

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public BallHistoryResponse getBalls(
            String matchId, long since) {

        if (since < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sequence cannot be negative"
            );
        }

        Match match = findMatch(matchId);

        long upperSequence = match.getLastSeq();

        if (since >= upperSequence) {
            return new BallHistoryResponse(List.of());
        }

        Map<Long, Player> players = getPlayers(matchId);

        Map<Long, Over> overs = new HashMap<>();
        Map<Long, Innings> innings = new HashMap<>();
        Map<Long, MatchCycle> cycles = new HashMap<>();

        List<BallResponse> responses = new ArrayList<>();

        long cursor = since;

        while (cursor < upperSequence) {

            List<Ball> batch = ballRepository
                    .findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
                            matchId,
                            cursor,
                            upperSequence,
                            PageRequest.of(0, BATCH_SIZE)
                    );

            if (batch.isEmpty()) {
                break;
            }

            responses.addAll(
                    convertBalls(
                            batch,
                            players,
                            overs,
                            innings,
                            cycles
                    )
            );

            cursor = batch.getLast().getSeq();
        }

        return new BallHistoryResponse(responses);
    }

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public List<BallResponse> getBallBatch(
            String matchId,
            long since,
            int limit) {

        if (since < 0) {
            throw new IllegalArgumentException(
                    "Sequence cannot be negative"
            );
        }

        if (limit < 1 || limit > BATCH_SIZE) {
            throw new IllegalArgumentException(
                    "Batch limit must be between 1 and 500"
            );
        }

        Match match = findMatch(matchId);

        long upperSequence = match.getLastSeq();

        if (since >= upperSequence) {
            return List.of();
        }

        List<Ball> balls = ballRepository
                .findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
                        matchId,
                        since,
                        upperSequence,
                        PageRequest.of(0, limit)
                );

        if (balls.isEmpty()) {
            return List.of();
        }

        Map<Long, Player> players = getPlayers(matchId);

        return convertBalls(
                balls,
                players,
                new HashMap<>(),
                new HashMap<>(),
                new HashMap<>()
        );
    }

    private Match findMatch(String matchId) {

        return matchRepository.findById(matchId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Match not found"
                        )
                );
    }

    private List<BallResponse> convertBalls(
            List<Ball> balls,
            Map<Long, Player> players,
            Map<Long, Over> overs,
            Map<Long, Innings> innings,
            Map<Long, MatchCycle> cycles) {

        List<BallResponse> responses =
                new ArrayList<>(balls.size());

        for (Ball ball : balls) {

            Over over = overs.computeIfAbsent(
                    ball.getOverId(),
                    id -> overRepository.findById(id)
                            .orElseThrow()
            );

            Innings currentInnings =
                    innings.computeIfAbsent(
                            over.getInningsId(),
                            id -> inningsRepository.findById(id)
                                    .orElseThrow()
                    );

            MatchCycle cycle = cycles.computeIfAbsent(
                    ball.getCycleId(),
                    id -> matchCycleRepository.findById(id)
                            .orElseThrow()
            );

            responses.add(
                    toBallResponse(
                            ball,
                            over,
                            currentInnings,
                            cycle,
                            players
                    )
            );
        }

        return responses;
    }

    private MatchResponse toMatchResponse(Match match) {

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(
                        match.getId(),
                        CycleStatus.LIVE
                )
                .orElse(null);

        if (cycle == null) {

            return new MatchResponse(
                    match.getId(),
                    match.getTeamA(),
                    match.getTeamB(),
                    match.getStatus().name(),
                    match.getOversPerInnings(),
                    match.getLastSeq(),
                    0,
                    0,
                    null,
                    null,
                    0,
                    0,
                    0,
                    "0.0",
                    0.0,
                    null,
                    null,
                    null,
                    null
            );
        }

        Innings innings = inningsRepository
                .findByCycleIdAndStatus(
                        cycle.getId(),
                        InningsStatus.LIVE
                )
                .orElseThrow();

        Map<Long, Player> players = getPlayers(match.getId());

        boolean teamABatting =
                innings.getBattingSide() == 'A';

        String battingTeam = teamABatting
                ? match.getTeamA()
                : match.getTeamB();

        String bowlingTeam = teamABatting
                ? match.getTeamB()
                : match.getTeamA();

        Integer target = null;

        if (innings.getInningsNumber() == 2) {

            target = inningsRepository
                    .findByCycleIdAndInningsNumber(
                            cycle.getId(), 1)
                    .orElseThrow()
                    .getRuns() + 1;
        }

        return new MatchResponse(
                match.getId(),
                match.getTeamA(),
                match.getTeamB(),
                match.getStatus().name(),
                match.getOversPerInnings(),
                match.getLastSeq(),
                cycle.getCycleNumber(),
                innings.getInningsNumber(),
                battingTeam,
                bowlingTeam,
                innings.getRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                innings.getOvers(),
                round(innings.getRunRate()),
                target,
                playerName(players, innings.getStrikerId()),
                playerName(players, innings.getNonStrikerId()),
                playerName(players, innings.getCurrentBowlerId())
        );
    }

    private BallResponse toBallResponse(
            Ball ball,
            Over over,
            Innings innings,
            MatchCycle cycle,
            Map<Long, Player> players) {

        int legalBalls = ball.getLegalBallsAfter();

        String overs = (legalBalls / 6)
                + "." + (legalBalls % 6);

        double runRate = legalBalls == 0
                ? 0.0
                : ball.getScoreAfter() * 6.0 / legalBalls;

        return new BallResponse(
                "ball",
                ball.getMatchId(),
                ball.getSeq(),
                cycle.getCycleNumber(),
                innings.getInningsNumber(),
                over.getOverNumber(),
                ball.getDeliveryNumber(),
                playerName(players, ball.getBatterId()),
                playerName(players, ball.getBowlerId()),
                ball.getBatterRuns(),
                ball.getExtraRuns(),
                ball.getTotalRuns(),
                ball.getExtraType().name(),
                ball.isLegal(),
                ball.isWicket(),
                playerName(players, ball.getDismissedPlayerId()),
                ball.getScoreAfter(),
                ball.getWicketsAfter(),
                legalBalls,
                overs,
                round(runRate),
                ball.getCreatedAt()
        );
    }

    private Map<Long, Player> getPlayers(String matchId) {

        return playerRepository.findByMatchId(matchId)
                .stream()
                .collect(Collectors.toMap(
                        Player::getId,
                        Function.identity()
                ));
    }

    private String playerName(
            Map<Long, Player> players, Long playerId) {

        if (playerId == null) {
            return null;
        }

        Player player = players.get(playerId);

        return player == null ? null : player.getName();
    }

    private double round(double value) {

        return Math.round(value * 100.0) / 100.0;
    }
}