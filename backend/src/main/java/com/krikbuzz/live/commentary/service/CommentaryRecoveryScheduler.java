
package com.krikbuzz.live.commentary.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "krikbuzz.commentary.recovery.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class CommentaryRecoveryScheduler {

    private final CommentaryRecoveryService recoveryService;

    private final ScheduledExecutorService executor =
            Executors.newSingleThreadScheduledExecutor(
                    Thread.ofPlatform()
                            .daemon(true)
                            .name("commentary-recovery")
                            .factory()
            );

    @PostConstruct
    public void start() {

        executor.scheduleWithFixedDelay(
                this::recoverSafely,
                30,
                30,
                TimeUnit.SECONDS
        );

        log.info("Commentary recovery scheduler started");
    }

    private void recoverSafely() {

        try {

            recoveryService.recoverMissingCommentary();

        } catch (RuntimeException exception) {

            log.error(
                    "Commentary recovery cycle failed",
                    exception
            );
        }
    }

    @PreDestroy
    public void stop() {

        executor.shutdownNow();
    }
}
