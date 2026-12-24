
package com.krikbuzz.live.commentary.event;

import com.krikbuzz.live.commentary.service.CommentaryService;
import com.krikbuzz.live.match.event.BallCommittedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

@Slf4j
@Component
@ConditionalOnProperty(
        name = "krikbuzz.commentary.processing.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class CommentaryEventListener {

    private final CommentaryService commentaryService;

    private final ExecutorService commentaryExecutor;

    public CommentaryEventListener(
            CommentaryService commentaryService,
            @Qualifier("commentaryExecutor")
            ExecutorService commentaryExecutor
    ) {

        this.commentaryService = commentaryService;
        this.commentaryExecutor = commentaryExecutor;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onBallCommitted(BallCommittedEvent event) {

        try {

            commentaryExecutor.execute(() -> {

                try {

                    commentaryService.processBall(
                            event.matchId(),
                            event.seq()
                    );

                } catch (RuntimeException exception) {

                    log.error(
                            "Commentary processing failed: matchId={}, seq={}",
                            event.matchId(),
                            event.seq(),
                            exception
                    );
                }
            });

        } catch (RejectedExecutionException exception) {

            log.warn(
                    "Commentary queue unavailable: matchId={}, seq={}",
                    event.matchId(),
                    event.seq()
            );
        }
    }
}
