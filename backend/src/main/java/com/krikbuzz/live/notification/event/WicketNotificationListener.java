package com.krikbuzz.live.notification.event;

import com.krikbuzz.live.match.event.BallCommittedEvent;

import com.krikbuzz.live.notification.config.PushNotificationExecutor;
import com.krikbuzz.live.notification.config.PushRuntime;
import com.krikbuzz.live.notification.service.WicketNotificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class WicketNotificationListener {

    private final PushRuntime runtime;

    private final PushNotificationExecutor executor;

    private final WicketNotificationService notificationService;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onBallCommitted(BallCommittedEvent event) {

        if (!runtime.isReady()) {
            return;
        }

        executor.submit(
                () -> notificationService.processBall(
                        event.matchId(),
                        event.seq()
                )
        );
    }
}
