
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

class CommentaryServiceTest {

    private MatchQueryService matchQueryService;

    private CommentaryRepository commentaryRepository;

    private FallbackCommentaryGenerator fallbackGenerator;

    private AiCommentaryGenerator aiGenerator;

    private AiProperties aiProperties;

    private CommentaryDeliveryDispatcher commentaryDispatcher;

    private CommentaryService commentaryService;

    private BallResponse ball;

    private CommentaryResponse fallbackResponse;

    private CommentaryResponse aiResponse;

    private static final String MATCH_ID = "demo";

    private static final long SEQ = 101L;

    private static final String MODEL =
            "gemini-3.5-flash-lite";

    private static final String FALLBACK =
            "Six runs for Virat Kohli! Score: 86/2 (10.3 overs).";

    private static final String AI_COMMENTARY =
            "What a moment! " + FALLBACK;

    @BeforeEach
    void setUp() {

        matchQueryService = mock(MatchQueryService.class);

        commentaryRepository = mock(CommentaryRepository.class);

        fallbackGenerator = mock(FallbackCommentaryGenerator.class);

        aiGenerator = mock(AiCommentaryGenerator.class);

        aiProperties = mock(AiProperties.class);

        commentaryDispatcher =
                mock(CommentaryDeliveryDispatcher.class);

        commentaryService = new CommentaryService(
                matchQueryService,
                commentaryRepository,
                fallbackGenerator,
                aiGenerator,
                aiProperties,
                commentaryDispatcher
        );

        ball = mock(BallResponse.class);

        when(ball.seq()).thenReturn(SEQ);

        Instant now = Instant.parse(
                "2026-12-24T10:00:00Z"
        );

        fallbackResponse = new CommentaryResponse(
                "commentary",
                MATCH_ID,
                SEQ,
                FALLBACK,
                CommentarySource.FALLBACK,
                null,
                now,
                now
        );

        aiResponse = new CommentaryResponse(
                "commentary",
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                CommentarySource.AI,
                MODEL,
                now,
                now.plusSeconds(1)
        );

        when(commentaryRepository.findByMatchIdAndSeq(
                MATCH_ID,
                SEQ
        )).thenReturn(Optional.empty());

        when(matchQueryService.getBallBatch(
                MATCH_ID,
                SEQ - 1,
                1
        )).thenReturn(List.of(ball));

        when(fallbackGenerator.generate(ball))
                .thenReturn(FALLBACK);

        when(commentaryRepository.saveFallback(
                MATCH_ID,
                SEQ,
                FALLBACK
        )).thenReturn(Optional.of(fallbackResponse));

        when(aiProperties.getModelFor(
                AiTaskType.COMMENTARY
        )).thenReturn(MODEL);

        when(aiGenerator.generate(ball))
                .thenReturn(AI_COMMENTARY);

        when(commentaryRepository.saveAiCommentary(
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                MODEL
        )).thenReturn(Optional.of(aiResponse));
    }

    @Test
    void shouldPersistFallbackWhenAiDisabled() {

        when(aiProperties.isEnabled()).thenReturn(false);

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryRepository).saveFallback(
                MATCH_ID,
                SEQ,
                FALLBACK
        );

        verify(commentaryDispatcher)
                .broadcast(fallbackResponse);

        verifyNoInteractions(aiGenerator);
    }

    @Test
    void shouldUpgradeFallbackWhenAiSucceeds() {

        when(aiProperties.isEnabled()).thenReturn(true);

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryRepository).saveAiCommentary(
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                MODEL
        );

        verify(commentaryDispatcher)
                .broadcast(fallbackResponse);

        verify(commentaryDispatcher)
                .broadcast(aiResponse);
    }

    @Test
    void shouldPersistFallbackBeforeCallingAi() {

        when(aiProperties.isEnabled()).thenReturn(true);

        commentaryService.processBall(MATCH_ID, SEQ);

        InOrder order = inOrder(
                commentaryRepository,
                commentaryDispatcher,
                aiGenerator
        );

        order.verify(commentaryRepository).saveFallback(
                MATCH_ID,
                SEQ,
                FALLBACK
        );

        order.verify(commentaryDispatcher)
                .broadcast(fallbackResponse);

        order.verify(aiGenerator).generate(ball);

        order.verify(commentaryRepository).saveAiCommentary(
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                MODEL
        );

        order.verify(commentaryDispatcher)
                .broadcast(aiResponse);
    }

    @Test
    void shouldPreserveFallbackWhenAiUnavailable() {

        when(aiProperties.isEnabled()).thenReturn(true);

        when(aiGenerator.generate(ball)).thenThrow(
                new AiUnavailableException(
                        "Provider unavailable",
                        503
                )
        );

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryRepository).saveFallback(
                MATCH_ID,
                SEQ,
                FALLBACK
        );

        verify(commentaryRepository, never())
                .saveAiCommentary(
                        anyString(),
                        anyLong(),
                        anyString(),
                        anyString()
                );

        verify(commentaryDispatcher)
                .broadcast(fallbackResponse);
    }

    @Test
    void shouldPreserveFallbackWhenQuotaExceeded() {

        when(aiProperties.isEnabled()).thenReturn(true);

        when(aiGenerator.generate(ball)).thenThrow(
                new AiUnavailableException(
                        "Quota exceeded",
                        429
                )
        );

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryDispatcher)
                .broadcast(fallbackResponse);

        verify(commentaryRepository, never())
                .saveAiCommentary(
                        anyString(),
                        anyLong(),
                        anyString(),
                        anyString()
                );
    }

    @Test
    void shouldSkipExistingAiCommentary() {

        when(commentaryRepository.findByMatchIdAndSeq(
                MATCH_ID,
                SEQ
        )).thenReturn(Optional.of(aiResponse));

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                matchQueryService,
                fallbackGenerator,
                aiGenerator,
                commentaryDispatcher
        );
    }

    @Test
    void shouldUpgradeExistingFallbackWithoutReinserting() {

        when(aiProperties.isEnabled()).thenReturn(true);

        when(commentaryRepository.findByMatchIdAndSeq(
                MATCH_ID,
                SEQ
        )).thenReturn(Optional.of(fallbackResponse));

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryRepository, never())
                .saveFallback(
                        anyString(),
                        anyLong(),
                        anyString()
                );

        verify(commentaryRepository).saveAiCommentary(
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                MODEL
        );

        verify(commentaryDispatcher)
                .broadcast(aiResponse);
    }

    @Test
    void shouldSkipMissingBall() {

        when(matchQueryService.getBallBatch(
                MATCH_ID,
                SEQ - 1,
                1
        )).thenReturn(List.of());

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                fallbackGenerator,
                aiGenerator,
                commentaryDispatcher
        );
    }

    @Test
    void shouldSkipUnexpectedSequence() {

        when(ball.seq()).thenReturn(SEQ + 1);

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                fallbackGenerator,
                aiGenerator,
                commentaryDispatcher
        );
    }

    @Test
    void shouldNotBroadcastDuplicateFallback() {

        when(aiProperties.isEnabled()).thenReturn(false);

        when(commentaryRepository.saveFallback(
                MATCH_ID,
                SEQ,
                FALLBACK
        )).thenReturn(Optional.empty());

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(commentaryDispatcher);
    }

    @Test
    void shouldNotBroadcastDuplicateAiUpgrade() {

        when(aiProperties.isEnabled()).thenReturn(true);

        when(commentaryRepository.saveAiCommentary(
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                MODEL
        )).thenReturn(Optional.empty());

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryDispatcher)
                .broadcast(fallbackResponse);

        verify(commentaryDispatcher, never())
                .broadcast(aiResponse);
    }

    @Test
    void shouldContinueWhenFallbackBroadcastFails() {

        when(aiProperties.isEnabled()).thenReturn(true);

        doThrow(new IllegalStateException(
                "WebSocket unavailable"
        )).when(commentaryDispatcher)
                .broadcast(fallbackResponse);

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryRepository).saveAiCommentary(
                MATCH_ID,
                SEQ,
                AI_COMMENTARY,
                MODEL
        );

        verify(commentaryDispatcher)
                .broadcast(aiResponse);
    }
}
