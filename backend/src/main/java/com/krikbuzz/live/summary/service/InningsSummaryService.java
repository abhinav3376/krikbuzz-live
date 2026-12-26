package com.krikbuzz.live.summary.service;

import com.krikbuzz.live.ai.config.AiProperties;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;

import com.krikbuzz.live.summary.dto.InningsStatistics;
import com.krikbuzz.live.summary.dto.InningsSummaryResponse;
import com.krikbuzz.live.summary.repository.InningsStatisticsRepository;
import com.krikbuzz.live.summary.repository.InningsSummaryRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class InningsSummaryService {

    private final InningsStatisticsRepository statisticsRepository;

    private final InningsSummaryRepository summaryRepository;

    private final FallbackInningsSummaryGenerator fallbackGenerator;

    private final AiInningsSummaryGenerator aiGenerator;

    private final AiProperties aiProperties;

    private final ApplicationEventPublisher eventPublisher;

    public void processInnings(long inningsId) {

        process(inningsId, true);
    }

    public void recoverInnings(long inningsId) {

        process(inningsId, false);
    }

    private void process(
            long inningsId,
            boolean allowAi
    ) {

        if (summaryRepository
                .findByInningsId(inningsId)
                .isPresent()) {

            return;
        }

        Optional<InningsStatistics> result =
                statisticsRepository.findCompletedInnings(
                        inningsId
                );

        if (result.isEmpty()) {
            return;
        }

        InningsStatistics stats = result.get();

        List<String> fallbackHighlights =
                fallbackGenerator.generate(stats);

        Optional<InningsSummaryResponse> saved =
                summaryRepository.saveFallback(
                        inningsId,
                        fallbackHighlights
                );

        if (saved.isEmpty()) {
            return;
        }

        publishSafely(saved.get());

        log.info(
                "Factual innings summary saved: matchId={}, inningsId={}",
                stats.matchId(),
                inningsId
        );

        if (!allowAi || !aiProperties.isEnabled()) {
            return;
        }

        try {

            List<String> aiHighlights =
                    aiGenerator.generate(stats);

            String model = aiProperties.getModelFor(
                    AiTaskType.INNINGS_SUMMARY
            );

            summaryRepository.saveAiSummary(
                    inningsId,
                    aiHighlights,
                    model
            ).ifPresent(summary -> {

                publishSafely(summary);

                log.info(
                        "AI innings summary saved: matchId={}, inningsId={}",
                        stats.matchId(),
                        inningsId
                );
            });

        } catch (AiUnavailableException exception) {

            log.debug(
                    "AI innings summary unavailable: inningsId={}",
                    inningsId
            );

        } catch (RuntimeException exception) {

            log.warn(
                    "Innings summary enrichment failed: inningsId={}",
                    inningsId,
                    exception
            );
        }
    }

    private void publishSafely(
            InningsSummaryResponse summary
    ) {

        try {

            eventPublisher.publishEvent(summary);

        } catch (RuntimeException exception) {

            log.warn(
                    "Innings summary event failed: inningsId={}",
                    summary.inningsId(),
                    exception
            );
        }
    }
}