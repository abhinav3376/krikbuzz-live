package com.krikbuzz.live.commentary.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.client.GeminiClient;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;
import com.krikbuzz.live.match.dto.BallResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BatchAiCommentaryGeneratorTest {

    private GeminiClient geminiClient;
    private FallbackCommentaryGenerator fallbackGenerator;
    private BatchAiCommentaryGenerator generator;

    @BeforeEach
    void setUp() {

        geminiClient = mock(GeminiClient.class);

        fallbackGenerator =
                mock(FallbackCommentaryGenerator.class);

        generator = new BatchAiCommentaryGenerator(
                geminiClient,
                new ObjectMapper(),
                fallbackGenerator
        );
    }

    private BallResponse ball(long seq, int runs) {

        BallResponse ball = mock(BallResponse.class);

        when(ball.matchId()).thenReturn("demo");
        when(ball.seq()).thenReturn(seq);
        when(ball.batterRuns()).thenReturn(runs);
        when(ball.extraType()).thenReturn("NONE");
        when(ball.isLegal()).thenReturn(true);

        when(fallbackGenerator.generate(ball))
                .thenReturn("Factual delivery " + seq);

        return ball;
    }

    private void respond(String response) {

        when(geminiClient.generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                anyInt()
        )).thenReturn(response);
    }

    @Test
    void shouldGenerateMultipleCommentariesWithOneRequest() {

        BallResponse first = ball(101, 0);
        BallResponse second = ball(102, 6);
        BallResponse third = ball(103, 1);

        respond("[\"N\",\"E\",\"C\"]");

        Map<Long, String> result = generator.generate(
                List.of(first, second, third)
        );

        assertEquals(3, result.size());

        assertTrue(result.get(101L)
                .contains("Factual delivery 101"));

        assertTrue(result.get(102L)
                .contains("Factual delivery 102"));

        assertEquals(
                "Factual delivery 103",
                result.get(103L)
        );

        verify(geminiClient, times(1)).generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                anyInt()
        );
    }

    @Test
    void shouldPreserveSequenceOrder() {

        respond("[\"C\",\"C\",\"C\"]");

        Map<Long, String> result = generator.generate(
                List.of(
                        ball(101, 1),
                        ball(102, 2),
                        ball(103, 3)
                )
        );

        assertEquals(
                List.of(101L, 102L, 103L),
                new ArrayList<>(result.keySet())
        );
    }

    @Test
    void shouldRejectInvalidJson() {

        respond("This is not JSON");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(
                        List.of(ball(101, 1))
                )
        );
    }

    @Test
    void shouldRejectUnexpectedResponseSize() {

        respond("[\"C\"]");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(
                        List.of(
                                ball(101, 1),
                                ball(102, 2)
                        )
                )
        );
    }

    @Test
    void shouldRejectUnknownStyle() {

        respond("[\"INVALID\"]");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(
                        List.of(ball(101, 1))
                )
        );
    }

    @Test
    void shouldRejectInventedCommentary() {

        respond("[\"Kohli scored 500 runs\"]");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(
                        List.of(ball(101, 1))
                )
        );
    }

    @Test
    void shouldRejectExcitedStyleForDotBall() {

        respond("[\"E\"]");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(
                        List.of(ball(101, 0))
                )
        );
    }

    @Test
    void shouldAllowExcitedStyleForBoundary() {

        respond("[\"E\"]");

        Map<Long, String> result = generator.generate(
                List.of(ball(101, 4))
        );

        assertTrue(result.get(101L)
                .contains("Factual delivery 101"));
    }

    @Test
    void shouldPropagateProviderFailure() {

        when(geminiClient.generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                anyInt()
        )).thenThrow(
                new AiUnavailableException(
                        "Provider unavailable"
                )
        );

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(
                        List.of(ball(101, 1))
                )
        );
    }

    @Test
    void shouldSupportMaximumBatchSize() {

        int size =
                BatchAiCommentaryGenerator.MAX_BATCH_SIZE;

        List<BallResponse> balls = new ArrayList<>();

        for (int i = 1; i <= size; i++) {
            balls.add(ball(i, 1));
        }

        String response = "[" +
                String.join(
                        ",",
                        java.util.Collections.nCopies(
                                size,
                                "\"C\""
                        )
                ) + "]";

        respond(response);

        Map<Long, String> result =
                generator.generate(balls);

        assertEquals(size, result.size());

        verify(geminiClient, times(1)).generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                anyInt()
        );
    }
}