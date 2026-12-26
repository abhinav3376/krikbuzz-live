package com.krikbuzz.live.summary.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.krikbuzz.live.ai.client.GeminiClient;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;
import com.krikbuzz.live.summary.dto.InningsHighlightCandidate;
import com.krikbuzz.live.summary.dto.InningsStatistics;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiInningsSummaryGeneratorTest {

    private GeminiClient geminiClient;
    private InningsHighlightCandidateGenerator candidateGenerator;
    private AiInningsSummaryGenerator generator;
    private InningsStatistics statistics;

    @BeforeEach
    void setUp() {
        geminiClient = mock(GeminiClient.class);

        candidateGenerator =
                new InningsHighlightCandidateGenerator(
                        new FallbackInningsSummaryGenerator()
                );

        generator = new AiInningsSummaryGenerator(
                geminiClient,
                new ObjectMapper(),
                candidateGenerator
        );

        statistics = new InningsStatistics(
                1L, "demo", 1L, 1, 1,
                "India", "Australia",
                185, 4, 120,
                122, 12, 5, 8,
                "Virat Kohli", 72, 45,
                "Mitchell Starc", 2, 28, 24,
                null, Instant.now()
        );
    }

    private void respond(String response) {
        when(geminiClient.generate(
                eq(AiTaskType.INNINGS_SUMMARY),
                anyString(),
                anyString(),
                anyInt()
        )).thenReturn(response);
    }

    private void assertRejected(String response) {
        respond(response);

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(statistics)
        );
    }

    @Test
    void shouldSelectExactlyThreeGroundedHighlights() {
        respond("[\"SCORE\",\"BATTING\",\"BOWLING\"]");

        List<String> result = generator.generate(statistics);

        assertEquals(
                new FallbackInningsSummaryGenerator()
                        .generate(statistics),
                result
        );

        verify(geminiClient, times(1)).generate(
                eq(AiTaskType.INNINGS_SUMMARY),
                anyString(),
                anyString(),
                eq(512)
        );
    }

    @Test
    void shouldSupportAdvancedStatisticalHighlights() {
        respond("[\"SCORE\",\"BATTER_IMPACT\",\"BOWLER_IMPACT\"]");

        List<String> result = generator.generate(statistics);

        assertTrue(result.get(1).contains("160.00"));
        assertTrue(result.get(2).contains("7.00"));
    }

    @Test
    void shouldCalculateBoundaryContribution() {
        respond("[\"SCORE\",\"BOUNDARIES\",\"BOWLING\"]");

        List<String> result = generator.generate(statistics);

        assertTrue(result.get(1).contains("78 runs"));
        assertTrue(result.get(1).contains("42.16%"));
    }

    @Test
    void shouldCalculateExtrasContribution() {
        respond("[\"SCORE\",\"BATTING\",\"EXTRAS\"]");

        List<String> result = generator.generate(statistics);

        assertTrue(result.get(2).contains("8 extras"));
        assertTrue(result.get(2).contains("4.32%"));
    }

    @Test
    void shouldOnlyReturnVerifiedCandidateText() {
        respond("[\"SCORE\",\"BATTER_IMPACT\",\"EXTRAS\"]");

        List<String> allowed = candidateGenerator
                .generate(statistics)
                .stream()
                .map(InningsHighlightCandidate::text)
                .toList();

        assertTrue(allowed.containsAll(
                generator.generate(statistics)
        ));
    }

    @Test
    void shouldRejectInvalidJson() {
        assertRejected("This is not JSON");
    }

    @Test
    void shouldRejectEmptyResponse() {
        assertRejected("");
    }

    @Test
    void shouldRejectNullResponse() {
        assertRejected(null);
    }

    @Test
    void shouldRejectUnknownIdentifier() {
        assertRejected(
                "[\"SCORE\",\"UNKNOWN\",\"BOWLING\"]"
        );
    }

    @Test
    void shouldRejectInventedStatistics() {
        assertRejected(
                "[\"SCORE\",\"Kohli scored 500 runs\",\"BOWLING\"]"
        );
    }

    @Test
    void shouldRejectDuplicateHighlights() {
        assertRejected(
                "[\"SCORE\",\"BATTING\",\"BATTING\"]"
        );
    }

    @Test
    void shouldRequireScoreAsFirstHighlight() {
        assertRejected(
                "[\"BATTING\",\"SCORE\",\"BOWLING\"]"
        );
    }

    @Test
    void shouldRejectTooFewHighlights() {
        assertRejected("[\"SCORE\",\"BATTING\"]");
    }

    @Test
    void shouldRejectTooManyHighlights() {
        assertRejected(
                "[\"SCORE\",\"BATTING\",\"BOWLING\",\"EXTRAS\"]"
        );
    }

    @Test
    void shouldRejectNonStringIdentifiers() {
        assertRejected("[\"SCORE\",123,\"BOWLING\"]");
    }

    @Test
    void shouldRejectJsonObject() {
        assertRejected("{\"highlight\":\"SCORE\"}");
    }

    @Test
    void shouldRejectTrailingContent() {
        assertRejected(
                "[\"SCORE\",\"BATTING\",\"BOWLING\"] {}"
        );
    }

    @Test
    void shouldRejectMarkdownWrappedResponse() {
        assertRejected(
                "```json\n[\"SCORE\",\"BATTING\",\"BOWLING\"]\n```"
        );
    }

    @Test
    void shouldPropagateProviderFailure() {
        when(geminiClient.generate(
                eq(AiTaskType.INNINGS_SUMMARY),
                anyString(),
                anyString(),
                anyInt()
        )).thenThrow(
                new AiUnavailableException("Provider unavailable")
        );

        assertThrows(
                AiUnavailableException.class,
                () -> generator.generate(statistics)
        );
    }
}
