package com.krikbuzz.live.match.event;

import com.krikbuzz.live.websocket.BallDeliveryDispatcher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class BallCommittedEventListener {

    private final BallDeliveryDispatcher deliveryDispatcher;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onBallCommitted(BallCommittedEvent event) {

        log.debug(
                "Ball committed successfully: matchId={}, seq={}",
                event.matchId(),
                event.seq()
        );

        deliveryDispatcher.requestDispatch();
    }
}