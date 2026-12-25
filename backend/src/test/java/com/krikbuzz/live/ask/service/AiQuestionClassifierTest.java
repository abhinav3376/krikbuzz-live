package com.krikbuzz.live.ask.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.krikbuzz.live.ai.client.GeminiClient;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;

import com.krikbuzz.live.ask.dto.AskIntent;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiQuestionClassifierTest {

    private static final List<String> ROSTER = List.of(
            "Virat Kohli",
            "Rohit Sharma",
            "Jasprit Bumrah",
            "Steve Smith",
            "Pat Cummins"
    );

    private GeminiClient geminiClient;

    private AiQuestionClassifier classifier;

    @BeforeEach
    void setUp() {

        geminiClient = mock(GeminiClient.class);

        classifier = new AiQuestionClassifier(
                geminiClient,
                new ObjectMapper()
        );
    }

    private void mockResponse(String response) {

        when(geminiClient.generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        )).thenReturn(response);
    }

    @Test
    void shouldClassifyCurrentScore() {

        mockResponse("""
                {
                    "intent": "CURRENT_SCORE",
                    "playerName": null
                }
                """);

        ClassifiedQuestion result = classifier.classify(
                "How is the batting side doing?",
                ROSTER
        );

        assertEquals(
                AskIntent.CURRENT_SCORE,
                result.intent()
        );

        assertNull(result.playerName());
    }

    @Test
    void shouldClassifyPlayerRuns() {

        mockResponse("""
                {
                    "intent": "PLAYER_RUNS",
                    "playerName": "Virat Kohli"
                }
                """);

        ClassifiedQuestion result = classifier.classify(
                "How many runs has Kohli scored?",
                ROSTER
        );

        assertEquals(
                AskIntent.PLAYER_RUNS,
                result.intent()
        );

        assertEquals(
                "Virat Kohli",
                result.playerName()
        );
    }

    @Test
    void shouldNormalizePlayerNameToRosterName() {

        mockResponse("""
                {
                    "intent": "PLAYER_WICKETS",
                    "playerName": "jasprit bumrah"
                }
                """);

        ClassifiedQuestion result = classifier.classify(
                "How many wickets has Bumrah taken?",
                ROSTER
        );

        assertEquals(
                AskIntent.PLAYER_WICKETS,
                result.intent()
        );

        assertEquals(
                "Jasprit Bumrah",
                result.playerName()
        );
    }

    @Test
    void shouldClassifyPlayerBattingStatistics() {

        mockResponse("""
                {
                    "intent": "PLAYER_BATTING_STATS",
                    "playerName": "Rohit Sharma"
                }
                """);

        ClassifiedQuestion result = classifier.classify(
                "Show Rohit's batting statistics",
                ROSTER
        );

        assertEquals(
                AskIntent.PLAYER_BATTING_STATS,
                result.intent()
        );

        assertEquals(
                "Rohit Sharma",
                result.playerName()
        );
    }

    @Test
    void shouldClassifyPlayerBowlingStatistics() {

        mockResponse("""
                {
                    "intent": "PLAYER_BOWLING_STATS",
                    "playerName": "Pat Cummins"
                }
                """);

        ClassifiedQuestion result = classifier.classify(
                "Give me Cummins bowling figures",
                ROSTER
        );

        assertEquals(
                AskIntent.PLAYER_BOWLING_STATS,
                result.intent()
        );

        assertEquals(
                "Pat Cummins",
                result.playerName()
        );
    }

    @Test
    void shouldRejectUnknownPlayer() {

        mockResponse("""
                {
                    "intent": "PLAYER_RUNS",
                    "playerName": "Unknown Player"
                }
                """);

        assertEquals(
                AskIntent.UNSUPPORTED,
                classifier.classify(
                        "How many runs?",
                        ROSTER
                ).intent()
        );
    }

    @Test
    void shouldRejectAmbiguousRosterName() {

        mockResponse("""
                {
                    "intent": "PLAYER_RUNS",
                    "playerName": "Virat Kohli"
                }
                """);

        List<String> ambiguousRoster = List.of(
                "Virat Kohli",
                "VIRAT KOHLI"
        );

        assertEquals(
                AskIntent.UNSUPPORTED,
                classifier.classify(
                        "How many runs has Kohli scored?",
                        ambiguousRoster
                ).intent()
        );
    }

    @Test
    void shouldRejectPartialPlayerNameReturnedByAi() {

        mockResponse("""
                {
                    "intent": "PLAYER_RUNS",
                    "playerName": "Kohli"
                }
                """);

        assertEquals(
                AskIntent.UNSUPPORTED,
                classifier.classify(
                        "Kohli runs?",
                        ROSTER
                ).intent()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "not valid JSON",
            "{}",
            "[]",
            "null",
            "{\"intent\":\"GENERATE_SQL\",\"playerName\":null}",
            "{\"intent\":\"CURRENT_SCORE\"}",
            "{\"intent\":123,\"playerName\":null}",
            "{\"intent\":\"PLAYER_RUNS\",\"playerName\":null}",
            "{\"intent\":\"PLAYER_RUNS\",\"playerName\":123}",
            "{\"intent\":\"CURRENT_SCORE\",\"playerName\":\"Virat Kohli\"}",
            "{\"intent\":\"CURRENT_SCORE\",\"playerName\":null,\"score\":999}",
            "{\"intent\":\"UNSUPPORTED\",\"playerName\":null}"
    })
    void shouldRejectInvalidOrUnsupportedResponses(
            String response
    ) {

        mockResponse(response);

        ClassifiedQuestion result = classifier.classify(
                "Test question",
                ROSTER
        );

        assertEquals(
                AskIntent.UNSUPPORTED,
                result.intent()
        );

        assertNull(result.playerName());
    }

    @Test
    void shouldRejectNullAiResponse() {

        mockResponse(null);

        assertEquals(
                AskIntent.UNSUPPORTED,
                classifier.classify(
                        "Test question",
                        ROSTER
                ).intent()
        );
    }

    @Test
    void shouldRejectOversizedAiResponse() {

        mockResponse("x".repeat(1001));

        assertEquals(
                AskIntent.UNSUPPORTED,
                classifier.classify(
                        "Test question",
                        ROSTER
                ).intent()
        );
    }

    @Test
    void shouldPropagateAiUnavailableException() {

        when(geminiClient.generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        )).thenThrow(
                new AiUnavailableException(
                        "Provider quota exceeded",
                        429
                )
        );

        assertThrows(
                AiUnavailableException.class,
                () -> classifier.classify(
                        "How many runs has Kohli scored?",
                        ROSTER
                )
        );
    }

    @Test
    void shouldUseDedicatedAskMatchQuota() {

        mockResponse("""
                {
                    "intent": "CURRENT_SCORE",
                    "playerName": null
                }
                """);

        classifier.classify(
                "How is the match going?",
                ROSTER
        );

        verify(geminiClient, times(1)).generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        );
    }
}