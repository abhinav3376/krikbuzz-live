
package com.krikbuzz.live.websocket;

import com.krikbuzz.live.chat.dto.ChatMessageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChatDeliveryDispatcher {

    private final MatchEventDeliveryDispatcher eventDispatcher;

    public void broadcast(ChatMessageResponse message) {

        eventDispatcher.broadcast(
                message.matchId(),
                "chat",
                message
        );
    }
}
