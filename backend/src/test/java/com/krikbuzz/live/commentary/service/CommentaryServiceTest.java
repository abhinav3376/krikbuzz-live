package com.krikbuzz.live.commentary.service;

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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommentaryServiceTest {

    private MatchQueryService matchQueryService;
    private CommentaryRepository commentaryRepository;
    private FallbackCommentaryGenerator fallbackGenerator;
    private CommentaryDeliveryDispatcher commentaryDispatcher;
    private CommentaryService commentaryService;

    private BallResponse ball;
    private CommentaryResponse fallbackResponse;

    private static final String MATCH_ID = "demo";
    private static final long SEQ = 101L;

    private static final String FALLBACK =
            "Six runs for Virat Kohli! Score: 86/2 (10.3 overs).";

    @BeforeEach
    void setUp() {

        matchQueryService = mock(MatchQueryService.class);
        commentaryRepository = mock(CommentaryRepository.class);
        fallbackGenerator = mock(FallbackCommentaryGenerator.class);
        commentaryDispatcher = mock(CommentaryDeliveryDispatcher.class);

        commentaryService = new CommentaryService(
                matchQueryService,
                commentaryRepository,
                fallbackGenerator,
                commentaryDispatcher
        );

        ball = mock(BallResponse.class);

        when(ball.seq()).thenReturn(SEQ);

        Instant now = Instant.parse("2026-12-24T10:00:00Z");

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

        when(commentaryRepository.findByMatchIdAndSeq(
                MATCH_ID, SEQ
        )).thenReturn(Optional.empty());

        when(matchQueryService.getBallBatch(
                MATCH_ID, SEQ - 1, 1
        )).thenReturn(List.of(ball));

        when(fallbackGenerator.generate(ball))
                .thenReturn(FALLBACK);

        when(commentaryRepository.saveFallback(
                MATCH_ID, SEQ, FALLBACK
        )).thenReturn(Optional.of(fallbackResponse));
    }

    @Test
    void shouldPersistFallbackCommentary() {

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryRepository).saveFallback(
                MATCH_ID, SEQ, FALLBACK
        );
    }

    @Test
    void shouldBroadcastPersistedCommentary() {

        commentaryService.processBall(MATCH_ID, SEQ);

        verify(commentaryDispatcher)
                .broadcast(fallbackResponse);
    }

    @Test
    void shouldPersistBeforeBroadcasting() {

        commentaryService.processBall(MATCH_ID, SEQ);

        InOrder order = inOrder(
                commentaryRepository,
                commentaryDispatcher
        );

        order.verify(commentaryRepository).saveFallback(
                MATCH_ID, SEQ, FALLBACK
        );

        order.verify(commentaryDispatcher)
                .broadcast(fallbackResponse);
    }

    @Test
    void shouldSkipExistingFallbackCommentary() {

        when(commentaryRepository.findByMatchIdAndSeq(
                MATCH_ID, SEQ
        )).thenReturn(Optional.of(fallbackResponse));

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                matchQueryService,
                fallbackGenerator,
                commentaryDispatcher
        );

        verify(commentaryRepository, never())
                .saveFallback(
                        anyString(),
                        anyLong(),
                        anyString()
                );
    }

    @Test
    void shouldSkipExistingAiCommentary() {

        Instant now = Instant.now();

        CommentaryResponse aiResponse =
                new CommentaryResponse(
                        "commentary",
                        MATCH_ID,
                        SEQ,
                        "What a moment! " + FALLBACK,
                        CommentarySource.AI,
                        "gemini-3.5-flash-lite",
                        now,
                        now
                );

        when(commentaryRepository.findByMatchIdAndSeq(
                MATCH_ID, SEQ
        )).thenReturn(Optional.of(aiResponse));

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                matchQueryService,
                fallbackGenerator,
                commentaryDispatcher
        );
    }

    @Test
    void shouldSkipMissingBall() {

        when(matchQueryService.getBallBatch(
                MATCH_ID, SEQ - 1, 1
        )).thenReturn(List.of());

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                fallbackGenerator,
                commentaryDispatcher
        );
    }

    @Test
    void shouldSkipUnexpectedSequence() {

        when(ball.seq()).thenReturn(SEQ + 1);

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(
                fallbackGenerator,
                commentaryDispatcher
        );
    }

    @Test
    void shouldNotBroadcastDuplicateFallback() {

        when(commentaryRepository.saveFallback(
                MATCH_ID, SEQ, FALLBACK
        )).thenReturn(Optional.empty());

        commentaryService.processBall(MATCH_ID, SEQ);

        verifyNoInteractions(commentaryDispatcher);
    }

    @Test
    void shouldHandleBroadcastFailure() {

        doThrow(new IllegalStateException(
                "WebSocket unavailable"
        )).when(commentaryDispatcher)
                .broadcast(fallbackResponse);

        assertDoesNotThrow(
                () -> commentaryService.processBall(
                        MATCH_ID, SEQ
                )
        );

        verify(commentaryRepository).saveFallback(
                MATCH_ID, SEQ, FALLBACK
        );
    }

    @Test
    void shouldNotBroadcastWhenPersistenceFails() {

        when(commentaryRepository.saveFallback(
                MATCH_ID, SEQ, FALLBACK
        )).thenThrow(
                new IllegalStateException(
                        "Database unavailable"
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> commentaryService.processBall(
                        MATCH_ID, SEQ
                )
        );

        verifyNoInteractions(commentaryDispatcher);
    }
}