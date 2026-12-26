package com.krikbuzz.live.commentary.service;

import com.krikbuzz.live.ai.config.AiProperties;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "krikbuzz.commentary.batch",
        name = "enabled",
        havingValue = "true"
)
public class BatchCommentaryScheduler {

    private static final long INITIAL_DELAY_SECONDS = 30;

    private static final long INTERVAL_SECONDS = 240;

    private static final String MATCH_ID = "demo";

    private final BatchCommentaryService batchCommentaryService;

    private final AiProperties aiProperties;

    private final AtomicBoolean started =
            new AtomicBoolean(false);

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(task -> {

                Thread thread = new Thread(
                        task,
                        "batch-commentary-scheduler"
                );

                thread.setDaemon(true);

                return thread;
            });

    @EventListener(ApplicationReadyEvent.class)
    public void start() {

        if (!aiProperties.isEnabled()) {
            return;
        }

        if (!started.compareAndSet(false, true)) {
            return;
        }

        scheduler.scheduleWithFixedDelay(
                this::enrichSafely,
                INITIAL_DELAY_SECONDS,
                INTERVAL_SECONDS,
                TimeUnit.SECONDS
        );

        log.info(
                "Batch commentary scheduler started: intervalSeconds={}",
                INTERVAL_SECONDS
        );
    }

    private void enrichSafely() {

        try {

            batchCommentaryService.enrichRecentCommentary(
                    MATCH_ID
            );

        } catch (RuntimeException exception) {

            log.warn(
                    "Batch commentary processing failed: matchId={}",
                    MATCH_ID,
                    exception
            );
        }
    }

    @PreDestroy
    public void shutdown() {

        scheduler.shutdownNow();

        log.info("Batch commentary scheduler stopped");
    }
}