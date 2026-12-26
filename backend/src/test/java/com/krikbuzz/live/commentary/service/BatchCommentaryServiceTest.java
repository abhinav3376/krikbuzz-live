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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BatchCommentaryServiceTest {

    private static final String MATCH_ID = "demo";

    private static final String MODEL =
            "gemini-3.5-flash-lite";

    private static final int BATCH_SIZE =
            BatchAiCommentaryGenerator.MAX_BATCH_SIZE;

    private CommentaryRepository repository;
    private MatchQueryService matchQueryService;
    private BatchAiCommentaryGenerator generator;
    private AiProperties aiProperties;
    private CommentaryDeliveryDispatcher dispatcher;

    private BatchCommentaryService service;

    private BallResponse firstBall;
    private BallResponse secondBall;

    private CommentaryResponse firstFallback;
    private CommentaryResponse secondFallback;

    private CommentaryResponse firstAi;
    private CommentaryResponse secondAi;

    @BeforeEach
    void setUp() {

        repository = mock(CommentaryRepository.class);
        matchQueryService = mock(MatchQueryService.class);
        generator = mock(BatchAiCommentaryGenerator.class);
        aiProperties = mock(AiProperties.class);
        dispatcher = mock(CommentaryDeliveryDispatcher.class);

        service = new BatchCommentaryService(
                repository,
                matchQueryService,
                generator,
                aiProperties,
                dispatcher
        );

        firstBall = mock(BallResponse.class);
        secondBall = mock(BallResponse.class);

        when(firstBall.seq()).thenReturn(101L);
        when(secondBall.seq()).thenReturn(102L);

        firstFallback = response(
                101L,
                CommentarySource.FALLBACK
        );

        secondFallback = response(
                102L,
                CommentarySource.FALLBACK
        );

        firstAi = response(
                101L,
                CommentarySource.AI
        );

        secondAi = response(
                102L,
                CommentarySource.AI
        );

        when(aiProperties.isEnabled())
                .thenReturn(true);

        when(aiProperties.getModelFor(
                AiTaskType.COMMENTARY
        )).thenReturn(MODEL);

        when(repository.findRecent(
                MATCH_ID, BATCH_SIZE
        )).thenReturn(
                List.of(firstFallback, secondFallback)
        );

        when(matchQueryService.getBallBatch(
                MATCH_ID, 100L, BATCH_SIZE
        )).thenReturn(
                List.of(firstBall, secondBall)
        );

        when(generator.generate(
                List.of(firstBall, secondBall)
        )).thenReturn(
                Map.of(
                        101L, firstAi.commentary(),
                        102L, secondAi.commentary()
                )
        );

        when(repository.saveAiCommentary(
                MATCH_ID,
                101L,
                firstAi.commentary(),
                MODEL
        )).thenReturn(Optional.of(firstAi));

        when(repository.saveAiCommentary(
                MATCH_ID,
                102L,
                secondAi.commentary(),
                MODEL
        )).thenReturn(Optional.of(secondAi));
    }

    private CommentaryResponse response(
            long seq,
            CommentarySource source
    ) {

        Instant now = Instant.now();

        String text = source == CommentarySource.AI
                ? "Match update: Delivery " + seq
                : "Delivery " + seq;

        return new CommentaryResponse(
                "commentary",
                MATCH_ID,
                seq,
                text,
                source,
                source == CommentarySource.AI
                        ? MODEL : null,
                now,
                now
        );
    }

    @Test
    void shouldSkipWhenAiDisabled() {

        when(aiProperties.isEnabled())
                .thenReturn(false);

        service.enrichRecentCommentary(MATCH_ID);

        verifyNoInteractions(
                repository,
                matchQueryService,
                generator,
                dispatcher
        );
    }

    @Test
    void shouldSkipEmptyCommentaryHistory() {

        when(repository.findRecent(
                MATCH_ID, BATCH_SIZE
        )).thenReturn(List.of());

        service.enrichRecentCommentary(MATCH_ID);

        verifyNoInteractions(
                matchQueryService,
                generator,
                dispatcher
        );
    }

    @Test
    void shouldSkipAlreadyEnrichedCommentary() {

        when(repository.findRecent(
                MATCH_ID, BATCH_SIZE
        )).thenReturn(List.of(firstAi, secondAi));

        service.enrichRecentCommentary(MATCH_ID);

        verifyNoInteractions(
                matchQueryService,
                generator,
                dispatcher
        );
    }

    @Test
    void shouldSkipMissingBallData() {

        when(matchQueryService.getBallBatch(
                MATCH_ID, 100L, BATCH_SIZE
        )).thenReturn(List.of());

        service.enrichRecentCommentary(MATCH_ID);

        verifyNoInteractions(generator, dispatcher);
    }

    @Test
    void shouldEnrichMultipleBallsInOneBatch() {

        service.enrichRecentCommentary(MATCH_ID);

        verify(generator, times(1))
                .generate(List.of(firstBall, secondBall));

        verify(repository).saveAiCommentary(
                MATCH_ID,
                101L,
                firstAi.commentary(),
                MODEL
        );

        verify(repository).saveAiCommentary(
                MATCH_ID,
                102L,
                secondAi.commentary(),
                MODEL
        );

        verify(dispatcher).broadcast(firstAi);
        verify(dispatcher).broadcast(secondAi);
    }

    @Test
    void shouldOnlyEnrichFallbackRecords() {

        when(repository.findRecent(
                MATCH_ID, BATCH_SIZE
        )).thenReturn(
                List.of(firstAi, secondFallback)
        );

        when(generator.generate(
                List.of(secondBall)
        )).thenReturn(
                Map.of(102L, secondAi.commentary())
        );

        service.enrichRecentCommentary(MATCH_ID);

        verify(generator).generate(List.of(secondBall));

        verify(repository, never()).saveAiCommentary(
                eq(MATCH_ID),
                eq(101L),
                anyString(),
                anyString()
        );

        verify(dispatcher).broadcast(secondAi);

        verify(dispatcher, never()).broadcast(firstAi);
    }

    @Test
    void shouldPreserveFallbackWhenProviderUnavailable() {

        when(generator.generate(
                List.of(firstBall, secondBall)
        )).thenThrow(
                new AiUnavailableException(
                        "Provider quota exhausted"
                )
        );

        assertDoesNotThrow(
                () -> service.enrichRecentCommentary(MATCH_ID)
        );

        verify(repository, never()).saveAiCommentary(
                anyString(),
                anyLong(),
                anyString(),
                anyString()
        );

        verifyNoInteractions(dispatcher);
    }

    @Test
    void shouldNotBroadcastDuplicateUpgrade() {

        when(repository.saveAiCommentary(
                MATCH_ID,
                101L,
                firstAi.commentary(),
                MODEL
        )).thenReturn(Optional.empty());

        service.enrichRecentCommentary(MATCH_ID);

        verify(dispatcher, never()).broadcast(firstAi);

        verify(dispatcher).broadcast(secondAi);
    }

    @Test
    void shouldContinueAfterPersistenceFailure() {

        when(repository.saveAiCommentary(
                MATCH_ID,
                101L,
                firstAi.commentary(),
                MODEL
        )).thenThrow(
                new IllegalStateException(
                        "Database write failed"
                )
        );

        assertDoesNotThrow(
                () -> service.enrichRecentCommentary(MATCH_ID)
        );

        verify(dispatcher, never()).broadcast(firstAi);

        verify(dispatcher).broadcast(secondAi);
    }

    @Test
    void shouldContinueAfterBroadcastFailure() {

        doThrow(
                new IllegalStateException(
                        "WebSocket unavailable"
                )
        ).when(dispatcher).broadcast(firstAi);

        assertDoesNotThrow(
                () -> service.enrichRecentCommentary(MATCH_ID)
        );

        verify(dispatcher).broadcast(secondAi);
    }

    @Test
    void shouldSkipMissingGeneratedCommentary() {

        when(generator.generate(
                List.of(firstBall, secondBall)
        )).thenReturn(
                Map.of(102L, secondAi.commentary())
        );

        service.enrichRecentCommentary(MATCH_ID);

        verify(repository, never()).saveAiCommentary(
                eq(MATCH_ID),
                eq(101L),
                anyString(),
                anyString()
        );

        verify(dispatcher).broadcast(secondAi);
    }
}