
package com.krikbuzz.live.commentary.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.client.GeminiClient;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;
import com.krikbuzz.live.match.dto.BallResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiCommentaryGeneratorTest {

    private GeminiClient geminiClient;

    private AiCommentaryGenerator generator;

    private FallbackCommentaryGenerator fallbackGenerator;

    @BeforeEach
    void setUp() {

        geminiClient = mock(GeminiClient.class);

        ObjectMapper objectMapper =
                new ObjectMapper().findAndRegisterModules();

        fallbackGenerator =
                new FallbackCommentaryGenerator();

        generator = new AiCommentaryGenerator(
                geminiClient,
                objectMapper,
                fallbackGenerator
        );
    }

    @Test
    void shouldGenerateNeutralCommentary() {

        mockResponse("NEUTRAL");

        String commentary = generator.generate(ball(1));

        assertTrue(
                commentary.startsWith("Match update: ")
        );

        assertTrue(commentary.contains("takes a single"));
    }

    @Test
    void shouldGenerateExcitedCommentaryForSix() {

        mockResponse("EXCITED");

        String commentary = generator.generate(ball(6));

        assertTrue(
                commentary.startsWith("What a moment! ")
        );

        assertTrue(commentary.contains("Six runs"));
    }

    @Test
    void shouldGenerateAnalyticalCommentary() {

        mockResponse("ANALYTICAL");

        String commentary = generator.generate(ball(2));

        assertTrue(
                commentary.startsWith("Delivery update: ")
        );
    }

    @Test
    void shouldGenerateConciseCommentary() {

        mockResponse("CONCISE");

        BallResponse ball = ball(0);

        assertEquals(
                fallbackGenerator.generate(ball),
                generator.generate(ball)
        );
    }

    @Test
    void shouldAcceptNormalizedStyleResponse() {

        mockResponse("  neutral  ");

        assertTrue(
                generator.generate(ball(1))
                        .startsWith("Match update: ")
        );
    }

    @Test
    void shouldRejectInvalidStyle() {

        mockResponse("UNKNOWN");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(ball(1))
        );
    }

    @Test
    void shouldRejectEmptyResponse() {

        mockResponse("");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(ball(1))
        );
    }

    @Test
    void shouldRejectNullResponse() {

        mockResponse(null);

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(ball(1))
        );
    }

    @Test
    void shouldRejectHallucinatedScore() {

        mockResponse(
                "Virat Kohli has scored 200 runs."
        );

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(ball(1))
        );
    }

    @Test
    void shouldRejectExcitedStyleForDotBall() {

        mockResponse("EXCITED");

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(ball(0))
        );
    }

    @Test
    void shouldPreserveFactualCommentary() {

        mockResponse("EXCITED");

        BallResponse ball = ball(6);

        String commentary = generator.generate(ball);

        assertEquals(
                "What a moment! "
                        + fallbackGenerator.generate(ball),
                commentary
        );
    }

    @Test
    void shouldUseCommentaryQuotaCategory() {

        mockResponse("NEUTRAL");

        generator.generate(ball(1));

        verify(geminiClient, times(1)).generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                eq(128)
        );
    }

    @Test
    void shouldPropagateProviderFailure() {

        when(geminiClient.generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                eq(128)
        )).thenThrow(
                new AiUnavailableException(
                        "Provider unavailable",
                        503
                )
        );

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(ball(1))
        );
    }

    private void mockResponse(String response) {

        when(geminiClient.generate(
                eq(AiTaskType.COMMENTARY),
                anyString(),
                anyString(),
                eq(128)
        )).thenReturn(response);
    }

    private BallResponse ball(int batterRuns) {

        int score = 80 + batterRuns;

        return new BallResponse(
                "ball",
                "demo",
                101L,
                1,
                1,
                11,
                3,
                "Virat Kohli",
                "Mitchell Starc",
                batterRuns,
                0,
                batterRuns,
                "NONE",
                true,
                false,
                null,
                score,
                2,
                63,
                "10.3",
                score * 6.0 / 63,
                Instant.parse("2026-12-24T10:00:00Z")
        );
    }
}
