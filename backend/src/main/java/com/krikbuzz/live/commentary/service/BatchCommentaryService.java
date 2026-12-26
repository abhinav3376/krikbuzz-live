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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class BatchCommentaryService {

    private static final int BATCH_SIZE =
            BatchAiCommentaryGenerator.MAX_BATCH_SIZE;

    private final CommentaryRepository commentaryRepository;

    private final MatchQueryService matchQueryService;

    private final BatchAiCommentaryGenerator batchGenerator;

    private final AiProperties aiProperties;

    private final CommentaryDeliveryDispatcher commentaryDispatcher;

    public void enrichRecentCommentary(String matchId) {

        if (!aiProperties.isEnabled()) {
            return;
        }

        List<CommentaryResponse> recent =
                commentaryRepository.findRecent(
                        matchId,
                        BATCH_SIZE
                );

        if (recent.isEmpty()) {
            return;
        }

        Set<Long> pendingSequences = new HashSet<>();

        for (CommentaryResponse commentary : recent) {

            if (commentary.source()
                    == CommentarySource.FALLBACK) {

                pendingSequences.add(commentary.seq());
            }
        }

        if (pendingSequences.isEmpty()) {
            return;
        }

        long firstSequence = recent.getFirst().seq();

        List<BallResponse> balls =
                matchQueryService.getBallBatch(
                        matchId,
                        firstSequence - 1,
                        BATCH_SIZE
                );

        List<BallResponse> pendingBalls = balls.stream()
                .filter(ball ->
                        pendingSequences.contains(ball.seq())
                )
                .toList();

        if (pendingBalls.isEmpty()) {
            return;
        }

        Map<Long, String> generated;

        try {

            generated = batchGenerator.generate(
                    pendingBalls
            );

        } catch (AiUnavailableException exception) {

            log.debug(
                    "Batch commentary unavailable: matchId={}, reason={}",
                    matchId,
                    exception.getMessage()
            );

            return;
        }

        String model = aiProperties.getModelFor(
                AiTaskType.COMMENTARY
        );

        int upgraded = 0;

        for (BallResponse ball : pendingBalls) {

            String commentary = generated.get(ball.seq());

            if (commentary == null) {
                continue;
            }

            try {

                var saved =
                        commentaryRepository.saveAiCommentary(
                                matchId,
                                ball.seq(),
                                commentary,
                                model
                        );

                if (saved.isPresent()) {

                    upgraded++;

                    broadcastSafely(saved.get());
                }

            } catch (RuntimeException exception) {

                log.warn(
                        "Unable to persist batch commentary: matchId={}, seq={}",
                        matchId,
                        ball.seq(),
                        exception
                );
            }
        }

        log.info(
                "AI commentary batch completed: matchId={}, requested={}, upgraded={}",
                matchId,
                pendingBalls.size(),
                upgraded
        );
    }

    private void broadcastSafely(
            CommentaryResponse commentary
    ) {

        try {

            commentaryDispatcher.broadcast(commentary);

        } catch (RuntimeException exception) {

            log.warn(
                    "Batch commentary broadcast failed: matchId={}, seq={}",
                    commentary.matchId(),
                    commentary.seq(),
                    exception
            );
        }
    }
}