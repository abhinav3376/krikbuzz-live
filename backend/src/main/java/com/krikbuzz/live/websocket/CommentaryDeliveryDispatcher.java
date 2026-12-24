
package com.krikbuzz.live.websocket;

import com.krikbuzz.live.commentary.dto.CommentaryResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CommentaryDeliveryDispatcher {

    private final MatchEventDeliveryDispatcher eventDispatcher;

    private final boolean broadcastEnabled;

    public CommentaryDeliveryDispatcher(
            MatchEventDeliveryDispatcher eventDispatcher,
            @Value("${krikbuzz.commentary.broadcast.enabled:false}")
            boolean broadcastEnabled
    ) {

        this.eventDispatcher = eventDispatcher;
        this.broadcastEnabled = broadcastEnabled;
    }

    public void broadcast(CommentaryResponse commentary) {

        if (!broadcastEnabled) {

            return;
        }

        eventDispatcher.broadcast(
                commentary.matchId(),
                "commentary",
                commentary
        );
    }
}
