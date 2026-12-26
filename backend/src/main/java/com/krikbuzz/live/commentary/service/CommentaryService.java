package com.krikbuzz.live.commentary.service;

import com.krikbuzz.live.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.commentary.repository.CommentaryRepository;
import com.krikbuzz.live.match.dto.BallResponse;
import com.krikbuzz.live.match.service.MatchQueryService;
import com.krikbuzz.live.websocket.CommentaryDeliveryDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentaryService {

    private final MatchQueryService matchQueryService;

    private final CommentaryRepository commentaryRepository;

    private final FallbackCommentaryGenerator fallbackGenerator;

    private final CommentaryDeliveryDispatcher commentaryDispatcher;

    public void processBall(String matchId, long seq) {

        if (commentaryRepository.findByMatchIdAndSeq(
                matchId,
                seq
        ).isPresent()) {

            return;
        }

        List<BallResponse> balls =
                matchQueryService.getBallBatch(
                        matchId,
                        seq - 1,
                        1
                );

        if (balls.isEmpty()) {
            return;
        }

        BallResponse ball = balls.getFirst();

        if (ball.seq() != seq) {
            return;
        }

        String commentary =
                fallbackGenerator.generate(ball);

        commentaryRepository.saveFallback(
                matchId,
                seq,
                commentary
        ).ifPresent(this::broadcastSafely);
    }

    private void broadcastSafely(
            CommentaryResponse commentary
    ) {

        try {

            commentaryDispatcher.broadcast(commentary);

        } catch (RuntimeException exception) {

            log.warn(
                    "Commentary broadcast failed: matchId={}, seq={}",
                    commentary.matchId(),
                    commentary.seq(),
                    exception
            );
        }
    }
}