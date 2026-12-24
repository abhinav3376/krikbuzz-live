
package com.krikbuzz.live.ai.quota;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AiTokenEstimatorTest {

    private final AiTokenEstimator estimator =
            new AiTokenEstimator();

    @Test
    void shouldEstimateEnglishPrompt() {

        String system = "Classify message";
        String prompt = "Great batting";

        int expected =
                system.getBytes(StandardCharsets.UTF_8).length
                        + prompt.getBytes(StandardCharsets.UTF_8).length
                        + 128
                        + 256;

        assertEquals(
                expected,
                estimator.estimate(system, prompt, 128)
        );
    }

    @Test
    void shouldEstimateHindiPrompt() {

        String system = "Moderate chat";
        String prompt = "बहुत अच्छी बल्लेबाजी";

        int expected =
                system.getBytes(StandardCharsets.UTF_8).length
                        + prompt.getBytes(StandardCharsets.UTF_8).length
                        + 128
                        + 256;

        assertEquals(
                expected,
                estimator.estimate(system, prompt, 128)
        );
    }

    @Test
    void shouldEstimateHinglishPrompt() {

        assertTrue(
                estimator.estimate(
                        "Moderate chat",
                        "Kya zabardast batting hai!",
                        128
                ) > 128
        );
    }

    @Test
    void shouldReserveMoreTokensForLongerPrompt() {

        int shortEstimate = estimator.estimate(
                "Generate commentary",
                "Six",
                128
        );

        int longEstimate = estimator.estimate(
                "Generate commentary",
                "The batter hits a six over the boundary",
                128
        );

        assertTrue(longEstimate > shortEstimate);
    }

    @Test
    void shouldIncludeOutputTokenBudget() {

        int smaller = estimator.estimate(
                "System",
                "Prompt",
                128
        );

        int larger = estimator.estimate(
                "System",
                "Prompt",
                256
        );

        assertEquals(128, larger - smaller);
    }

    @Test
    void shouldRejectNullSystemInstruction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> estimator.estimate(
                        null, "Prompt", 128
                )
        );
    }

    @Test
    void shouldRejectBlankSystemInstruction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> estimator.estimate(
                        " ", "Prompt", 128
                )
        );
    }

    @Test
    void shouldRejectNullPrompt() {

        assertThrows(
                IllegalArgumentException.class,
                () -> estimator.estimate(
                        "System", null, 128
                )
        );
    }

    @Test
    void shouldRejectBlankPrompt() {

        assertThrows(
                IllegalArgumentException.class,
                () -> estimator.estimate(
                        "System", " ", 128
                )
        );
    }

    @Test
    void shouldRejectZeroOutputTokens() {

        assertThrows(
                IllegalArgumentException.class,
                () -> estimator.estimate(
                        "System", "Prompt", 0
                )
        );
    }

    @Test
    void shouldRejectExcessiveOutputTokens() {

        assertThrows(
                IllegalArgumentException.class,
                () -> estimator.estimate(
                        "System", "Prompt", 2049
                )
        );
    }

    @Test
    void shouldAcceptMaximumOutputTokens() {

        assertDoesNotThrow(
                () -> estimator.estimate(
                        "System", "Prompt", 2048
                )
        );
    }
}
