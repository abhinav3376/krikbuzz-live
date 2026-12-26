package com.krikbuzz.live.websocket;

import com.krikbuzz.live.summary.dto.InningsSummaryResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class InningsSummaryDeliveryDispatcher {

    private final MatchEventDeliveryDispatcher eventDispatcher;

    private final boolean broadcastEnabled;

    public InningsSummaryDeliveryDispatcher(
            MatchEventDeliveryDispatcher eventDispatcher,

            @Value("${krikbuzz.summary.broadcast.enabled:false}")
            boolean broadcastEnabled
    ) {

        this.eventDispatcher = eventDispatcher;
        this.broadcastEnabled = broadcastEnabled;
    }

    @EventListener
    public void broadcast(
            InningsSummaryResponse summary
    ) {

        if (!broadcastEnabled) {
            return;
        }

        eventDispatcher.broadcast(
                summary.matchId(),
                "innings_summary",
                summary
        );
    }
}