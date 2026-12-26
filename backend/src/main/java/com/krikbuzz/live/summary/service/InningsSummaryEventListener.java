package com.krikbuzz.live.summary.service;

import com.krikbuzz.live.match.event.InningsCompletedEvent;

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
        prefix = "krikbuzz.summary.processing",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class InningsSummaryEventListener {

    private final InningsSummaryService summaryService;

    private final ExecutorService executor;

    public InningsSummaryEventListener(
            InningsSummaryService summaryService,

            @Qualifier("inningsSummaryExecutor")
            ExecutorService executor
    ) {

        this.summaryService = summaryService;
        this.executor = executor;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onInningsCompleted(
            InningsCompletedEvent event
    ) {

        try {

            executor.execute(() -> {

                try {

                    summaryService.processInnings(
                            event.inningsId()
                    );

                } catch (RuntimeException exception) {

                    log.error(
                            "Innings summary processing failed: matchId={}, inningsId={}",
                            event.matchId(),
                            event.inningsId(),
                            exception
                    );
                }
            });

        } catch (RejectedExecutionException exception) {

            log.warn(
                    "Innings summary queued for recovery: matchId={}, inningsId={}",
                    event.matchId(),
                    event.inningsId()
            );
        }
    }
}