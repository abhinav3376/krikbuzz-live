package com.krikbuzz.live.match.service;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.event.BallCommittedEvent;
import com.krikbuzz.live.match.event.InningsCompletedEvent;
import com.krikbuzz.live.match.exception.MatchNotFoundException;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import com.krikbuzz.live.match.scoring.ScoringEngine;
import com.krikbuzz.live.match.scoring.ScoringResult;
import com.krikbuzz.live.prediction.service.PredictionSettlementService;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BallProcessingService {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final BallRepository ballRepository;
    private final PlayerRepository playerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final PredictionSettlementService predictionSettlementService;

    private final ScoringEngine scoringEngine = new ScoringEngine();

    @Transactional
    public Ball processDelivery(String matchId,
                                DeliveryOutcome delivery) {

        Objects.requireNonNull(delivery);

        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() ->
                        new MatchNotFoundException(matchId));

        if (match.getStatus() != MatchStatus.LIVE) {
            throw new IllegalStateException("Match is not live");
        }

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(matchId, CycleStatus.LIVE)
                .orElseThrow(() ->
                        new IllegalStateException("No active match cycle"));

        Innings innings = inningsRepository
                .findByCycleIdAndStatus(
                        cycle.getId(), InningsStatus.LIVE)
                .orElseThrow(() ->
                        new IllegalStateException("No active innings"));

        int currentOverNumber = innings.getLegalBalls() / 6 + 1;

        Over currentOver = overRepository
                .findByInningsIdAndOverNumber(
                        innings.getId(),
                        currentOverNumber
                )
                .orElseThrow(() ->
                        new IllegalStateException("No active over"));

        Over over = overRepository
                .findByIdForUpdate(currentOver.getId())
                .orElseThrow();

        char battingSide = innings.getBattingSide();
        char bowlingSide = battingSide == 'A' ? 'B' : 'A';

        List<Player> batters = playerRepository
                .findByMatchIdAndTeamSideOrderByIdAsc(
                        matchId, battingSide);

        List<Player> bowlers = playerRepository
                .findByMatchIdAndTeamSideOrderByIdAsc(
                        matchId, bowlingSide)
                .stream()
                .filter(player ->
                        player.getPlayerRole() == PlayerRole.BOWLER
                                || player.getPlayerRole() == PlayerRole.ALL_ROUNDER)
                .toList();

        if (batters.size() != 11 || bowlers.size() < 5) {
            throw new IllegalStateException("Invalid team composition");
        }

        if (!innings.isPlayingStateInitialized()) {
            innings.initializePlayingState(
                    batters.get(0).getId(),
                    batters.get(1).getId(),
                    bowlers.get(0).getId()
            );
        }

        validatePlayingState(innings, batters, bowlers);

        if (over.getStatus() == OverStatus.OPEN) {
            over.lock();
        }

        if (over.getStatus() != OverStatus.LOCKED) {
            throw new IllegalStateException("Over is not active");
        }

        Integer target = calculateTarget(innings, cycle);

        ScoringResult result = scoringEngine.calculate(
                innings.getRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                over.getTotalRuns(),
                over.getLegalBalls(),
                over.getWickets(),
                match.getOversPerInnings(),
                target,
                delivery
        );

        Long batterId = innings.getStrikerId();
        Long bowlerId = innings.getCurrentBowlerId();

        int deliveryNumber = ballRepository
                .findFirstByOverIdOrderByDeliveryNumberDesc(
                        over.getId())
                .map(ball -> ball.getDeliveryNumber() + 1)
                .orElse(1);

        long sequence = match.nextSequence();

        innings.recordDelivery(
                delivery.totalRuns(),
                delivery.isLegal(),
                delivery.wicket()
        );

        over.recordDelivery(
                delivery.totalRuns(),
                delivery.isLegal(),
                delivery.wicket()
        );

        Ball ball = new Ball(
                matchId,
                cycle.getId(),
                over.getId(),
                sequence,
                deliveryNumber,
                batterId,
                bowlerId,
                delivery.batterRuns(),
                delivery.extraRuns(),
                delivery.extraType(),
                delivery.wicket(),
                delivery.wicket() ? batterId : null,
                result.runs(),
                result.wickets(),
                result.legalBalls()
        );

        ballRepository.save(ball);

        if (result.inningsComplete()) {

            over.markScored();

            predictionSettlementService.settleOver(over);

            predictionSettlementService.cancelUnplayedOvers(
                    innings.getId()
            );

            completeInnings(match, cycle, innings);

            eventPublisher.publishEvent(
                    new InningsCompletedEvent(
                            matchId,
                            cycle.getId(),
                            innings.getId()
                    )
            );

        } else {

            if (delivery.wicket()) {
                replaceDismissedBatter(innings, batters);
            }

            if (result.rotateStrike()) {
                innings.rotateStrike();
            }

            if (result.overComplete()) {

                over.markScored();

                predictionSettlementService.settleOver(over);

                changeBowler(innings, bowlers);

                int nextOverNumber = over.getOverNumber() + 1;

                overRepository
                        .findByInningsIdAndOverNumber(
                                innings.getId(),
                                nextOverNumber
                        )
                        .orElseGet(() ->
                                overRepository.save(
                                        new Over(
                                                innings.getId(),
                                                nextOverNumber
                                        )
                                )
                        );
            }
        }

        eventPublisher.publishEvent(
                new BallCommittedEvent(
                        matchId,
                        sequence
                )
        );

        return ball;
    }

    private Integer calculateTarget(Innings innings,
                                    MatchCycle cycle) {

        if (innings.getInningsNumber() == 1) {
            return null;
        }

        Innings firstInnings = inningsRepository
                .findByCycleIdAndInningsNumber(cycle.getId(), 1)
                .orElseThrow();

        if (firstInnings.getStatus() != InningsStatus.COMPLETED) {
            throw new IllegalStateException(
                    "First innings is not completed");
        }

        return Math.addExact(firstInnings.getRuns(), 1);
    }

    private void validatePlayingState(Innings innings,
                                      List<Player> batters,
                                      List<Player> bowlers) {

        boolean validStriker = batters.stream()
                .anyMatch(player ->
                        player.getId().equals(innings.getStrikerId()));

        boolean validNonStriker = batters.stream()
                .anyMatch(player ->
                        player.getId().equals(innings.getNonStrikerId()));

        boolean validBowler = bowlers.stream()
                .anyMatch(player ->
                        player.getId().equals(
                                innings.getCurrentBowlerId()));

        if (!validStriker || !validNonStriker || !validBowler
                || innings.getStrikerId().equals(
                innings.getNonStrikerId())) {
            throw new IllegalStateException("Invalid playing state");
        }
    }

    private void replaceDismissedBatter(Innings innings,
                                        List<Player> batters) {

        int nextIndex = innings.getNextBatterIndex();

        if (nextIndex >= batters.size()) {
            throw new IllegalStateException("No remaining batters");
        }

        innings.replaceStriker(
                batters.get(nextIndex).getId()
        );
    }

    private void changeBowler(Innings innings,
                              List<Player> bowlers) {

        for (int i = 0; i < bowlers.size(); i++) {

            if (bowlers.get(i).getId().equals(
                    innings.getCurrentBowlerId())) {

                int nextIndex = (i + 1) % bowlers.size();

                innings.changeBowler(
                        bowlers.get(nextIndex).getId()
                );

                return;
            }
        }

        throw new IllegalStateException("Current bowler not found");
    }

    private void completeInnings(Match match,
                                 MatchCycle cycle,
                                 Innings innings) {

        innings.complete();
        inningsRepository.saveAndFlush(innings);

        if (innings.getInningsNumber() == 1) {

            Innings secondInnings = inningsRepository
                    .findByCycleIdAndInningsNumber(
                            cycle.getId(), 2)
                    .orElseThrow();

            secondInnings.start();

            inningsRepository.saveAndFlush(secondInnings);

            overRepository.save(
                    new Over(secondInnings.getId(), 1)
            );

        } else {

            cycle.complete();
            matchCycleRepository.saveAndFlush(cycle);

            startNextCycle(match, cycle.getCycleNumber() + 1);
        }
    }

    private void startNextCycle(Match match,
                                int cycleNumber) {

        MatchCycle nextCycle = matchCycleRepository.saveAndFlush(
                new MatchCycle(match.getId(), cycleNumber)
        );

        Innings firstInnings = new Innings(
                nextCycle.getId(), 1, 'A'
        );

        firstInnings.start();

        inningsRepository.saveAndFlush(firstInnings);

        Innings secondInnings = new Innings(
                nextCycle.getId(), 2, 'B'
        );

        inningsRepository.save(secondInnings);

        overRepository.save(
                new Over(firstInnings.getId(), 1)
        );
    }
}