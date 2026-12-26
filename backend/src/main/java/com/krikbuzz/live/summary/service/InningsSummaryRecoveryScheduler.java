package com.krikbuzz.live.summary.service;

import com.krikbuzz.live.summary.repository.InningsSummaryRepository;

import jakarta.annotation.PreDestroy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "krikbuzz.summary.recovery",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class InningsSummaryRecoveryScheduler {

    private static final int INITIAL_DELAY_SECONDS = 30;

    private static final int INTERVAL_SECONDS = 60;

    private static final int RECOVERY_LIMIT = 10;

    private final InningsSummaryRepository summaryRepository;

    private final InningsSummaryService summaryService;

    private final AtomicBoolean started =
            new AtomicBoolean(false);

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(
                    runnable -> {

                        Thread thread = new Thread(
                                runnable,
                                "innings-summary-recovery"
                        );

                        thread.setDaemon(true);

                        return thread;
                    }
            );

    @EventListener(ApplicationReadyEvent.class)
    public void start() {

        if (!started.compareAndSet(false, true)) {
            return;
        }

        scheduler.scheduleWithFixedDelay(
                this::recoverSafely,
                INITIAL_DELAY_SECONDS,
                INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );

        log.info(
                "Innings summary recovery started: intervalSeconds={}, batchSize={}",
                INTERVAL_SECONDS,
                RECOVERY_LIMIT
        );
    }

    private void recoverSafely() {

        try {

            List<Long> missingInnings =
                    summaryRepository
                            .findMissingCompletedInnings(
                                    RECOVERY_LIMIT
                            );

            for (Long inningsId : missingInnings) {

                if (Thread.currentThread().isInterrupted()) {
                    return;
                }

                try {

                    summaryService.recoverInnings(
                            inningsId
                    );

                } catch (RuntimeException exception) {

                    log.warn(
                            "Innings summary recovery failed: inningsId={}",
                            inningsId,
                            exception
                    );
                }
            }

        } catch (RuntimeException exception) {

            log.error(
                    "Innings summary recovery cycle failed",
                    exception
            );
        }
    }

    @PreDestroy
    public void shutdown() {

        scheduler.shutdownNow();
    }
}