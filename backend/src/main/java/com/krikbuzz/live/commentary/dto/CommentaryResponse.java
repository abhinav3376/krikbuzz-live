
package com.krikbuzz.live.commentary.dto;

import java.time.Instant;

public record CommentaryResponse(
        String type,
        String matchId,
        long seq,
        String commentary,
        CommentarySource source,
        String model,
        Instant createdAt,
        Instant updatedAt
) {
}
