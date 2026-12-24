
package com.krikbuzz.live.chat.dto;

import java.util.List;

public record ChatHistoryResponse(
        String matchId,
        List<ChatMessageResponse> messages
) {
}
