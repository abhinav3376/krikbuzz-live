
package com.krikbuzz.live.commentary.service;

import com.krikbuzz.live.ai.config.AiProperties;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;
import com.krikbuzz.live.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.commentary.dto.CommentarySource;
import com.krikbuzz.live.commentary.repository.CommentaryRepository;
import com.krikbuzz.live.match.dto.BallResponse;
import com.krikbuzz.live.match.service.MatchQueryService;
import com.krikbuzz.live.websocket.CommentaryDeliveryDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentaryService {

    private final MatchQueryService matchQueryService;

    private final CommentaryRepository commentaryRepository;

    private final FallbackCommentaryGenerator fallbackGenerator;

    private final AiCommentaryGenerator aiGenerator;

    private final AiProperties aiProperties;

    private final CommentaryDeliveryDispatcher commentaryDispatcher;

    public void processBall(String matchId, long seq) {

        Optional<CommentaryResponse> existing =
                commentaryRepository.findByMatchIdAndSeq(
                        matchId,
                        seq
                );

        if (existing.isPresent()
                && existing.get().source()
                == CommentarySource.AI) {

            return;
        }

        List<BallResponse> balls =
                matchQueryService.getBallBatch(
                        matchId,
                        seq - 1,
                        1
                );

        if (balls.isEmpty()
                || balls.getFirst().seq() != seq) {

            log.warn(
                    "Commentary ball not found: matchId={}, seq={}",
                    matchId,
                    seq
            );

            return;
        }

        BallResponse ball = balls.getFirst();

        if (existing.isEmpty()) {

            String fallback =
                    fallbackGenerator.generate(ball);

            commentaryRepository.saveFallback(
                    matchId,
                    seq,
                    fallback
            ).ifPresent(this::broadcastSafely);
        }

        if (!aiProperties.isEnabled()) {

            return;
        }

        try {

            String commentary =
                    aiGenerator.generate(ball);

            String model =
                    aiProperties.getModelFor(
                            AiTaskType.COMMENTARY
                    );

            commentaryRepository.saveAiCommentary(
                    matchId,
                    seq,
                    commentary,
                    model
            ).ifPresent(this::broadcastSafely);

            log.debug(
                    "AI commentary processed: matchId={}, seq={}",
                    matchId,
                    seq
            );

        } catch (AiUnavailableException exception) {

            log.debug(
                    "Using fallback commentary: matchId={}, seq={}, reason={}",
                    matchId,
                    seq,
                    exception.getMessage()
            );
        }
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
