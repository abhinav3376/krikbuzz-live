package com.krikbuzz.live.match.simulator;

import com.krikbuzz.live.match.entity.Ball;
import com.krikbuzz.live.match.service.BallProcessingService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(
        prefix = "krikbuzz.simulator",
        name = "enabled",
        havingValue = "true"
)
public class MatchSimulator {

    private static final String MATCH_ID = "demo";

    private final DeliveryGenerator deliveryGenerator;
    private final BallProcessingService ballProcessingService;

    private volatile boolean ready = false;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {

        ready = true;

        log.info("Automatic demo match simulator enabled.");
    }

    @Scheduled(
            fixedDelayString = "${krikbuzz.simulator.interval-ms:2000}",
            initialDelayString = "${krikbuzz.simulator.initial-delay-ms:2000}"
    )
    public void simulateDelivery() {

        if (!ready) {
            return;
        }

        try {

            Ball ball = ballProcessingService.processDelivery(
                    MATCH_ID,
                    deliveryGenerator.generate()
            );

            log.debug(
                    "Delivery committed: match={}, seq={}, score={}/{}",
                    MATCH_ID,
                    ball.getSeq(),
                    ball.getScoreAfter(),
                    ball.getWicketsAfter()
            );

        } catch (Exception exception) {

            log.error(
                    "Failed to simulate delivery for match {}",
                    MATCH_ID,
                    exception
            );
        }
    }
}