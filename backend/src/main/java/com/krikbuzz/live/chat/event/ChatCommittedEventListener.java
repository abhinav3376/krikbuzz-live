
package com.krikbuzz.live.chat.event;

import com.krikbuzz.live.websocket.ChatDeliveryDispatcher;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ChatCommittedEventListener {

    private final ChatDeliveryDispatcher chatDeliveryDispatcher;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void onChatCommitted(ChatCommittedEvent event) {

        try {

            chatDeliveryDispatcher.broadcast(
                    event.message()
            );

        } catch (RuntimeException exception) {

            log.error(
                    "Unable to broadcast committed chat message: id={}",
                    event.message().id(),
                    exception
            );
        }
    }
}
