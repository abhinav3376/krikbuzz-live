package com.krikbuzz.live.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.krikbuzz.live.match.dto.BallResponse;
import com.krikbuzz.live.match.service.MatchQueryService;

import com.krikbuzz.live.notification.config.PushRuntime;
import com.krikbuzz.live.notification.dto.StoredPushSubscription;
import com.krikbuzz.live.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WicketNotificationService {

    private static final int BATCH_SIZE = 50;

    private static final int MAX_SUBSCRIPTIONS = 500;

    private static final Duration MAX_EVENT_AGE =
            Duration.ofSeconds(30);

    private final PushRuntime runtime;

    private final MatchQueryService matchQueryService;

    private final PushSubscriptionRepository repository;

    private final WebPushDeliveryService deliveryService;

    private final ObjectMapper objectMapper;

    public void processBall(String matchId, long sequence) {

        if (!runtime.isReady()) {
            return;
        }

        try {

            List<BallResponse> balls =
                    matchQueryService.getBallBatch(
                            matchId,
                            sequence - 1,
                            1
                    );

            if (balls.isEmpty()) {
                return;
            }

            BallResponse ball = balls.getFirst();

            if (ball.seq() != sequence
                    || !ball.isWicket()
                    || isExpired(ball)) {

                return;
            }

            String player = ball.dismissedPlayer();

            if (player == null || player.isBlank()) {
                player = "Batter";
            }

            String body = player + " is out! "
                    + ball.scoreAfter()
                    + "/"
                    + ball.wicketsAfter()
                    + " ("
                    + ball.overs()
                    + " overs)";

            String payload = objectMapper.writeValueAsString(
                    Map.of(
                            "type", "wicket",
                            "title", "WICKET! - Krikbuzz Live",
                            "body", body,
                            "matchId", matchId,
                            "seq", sequence,
                            "tag", "wicket-" + matchId + "-" + sequence,
                            "url", "/"
                    )
            );

            deliverToSubscribers(ball, payload);

        } catch (Exception exception) {

            log.warn(
                    "Wicket notification processing failed: match={}, seq={}, reason={}",
                    matchId,
                    sequence,
                    exception.getClass().getSimpleName()
            );
        }
    }

    private void deliverToSubscribers(
            BallResponse ball,
            String payload
    ) {

        long cursor = 0;

        int attempted = 0;

        int delivered = 0;

        while (attempted < MAX_SUBSCRIPTIONS
                && !isExpired(ball)
                && !Thread.currentThread().isInterrupted()) {

            int limit = Math.min(
                    BATCH_SIZE,
                    MAX_SUBSCRIPTIONS - attempted
            );

            List<StoredPushSubscription> subscriptions =
                    repository.findByMatchId(
                            ball.matchId(),
                            cursor,
                            limit
                    );

            if (subscriptions.isEmpty()) {
                break;
            }

            for (StoredPushSubscription subscription : subscriptions) {

                if (isExpired(ball)
                        || Thread.currentThread().isInterrupted()) {

                    break;
                }

                cursor = subscription.id();

                attempted++;

                if (deliveryService.deliver(
                        subscription,
                        payload
                )) {

                    delivered++;
                }
            }

            if (subscriptions.size() < limit) {
                break;
            }
        }

        log.info(
                "Wicket push processed: match={}, seq={}, attempted={}, accepted={}",
                ball.matchId(),
                ball.seq(),
                attempted,
                delivered
        );
    }

    private boolean isExpired(BallResponse ball) {

        return ball.createdAt() == null
                || ball.createdAt()
                        .plus(MAX_EVENT_AGE)
                        .isBefore(Instant.now());
    }
}
