
package com.krikbuzz.live.commentary.dto;

import java.util.List;

public record CommentaryHistoryResponse(
        String matchId,
        List<CommentaryResponse> commentary
) {
}
