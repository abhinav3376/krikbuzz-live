
package com.krikbuzz.live.commentary.service;

import com.krikbuzz.live.match.dto.BallResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class FallbackCommentaryGeneratorTest {

    private final FallbackCommentaryGenerator generator =
            new FallbackCommentaryGenerator();

    @Test
    void shouldGenerateDotBallCommentary() {

        String commentary = generator.generate(
                ball(0, 0, "NONE", false)
        );

        assertTrue(commentary.contains("Dot ball"));
        assertTrue(commentary.contains("Virat Kohli"));
        assertTrue(commentary.contains("Mitchell Starc"));
    }

    @Test
    void shouldGenerateSingleCommentary() {

        String commentary = generator.generate(
                ball(1, 0, "NONE", false)
        );

        assertTrue(commentary.contains("takes a single"));
    }

    @Test
    void shouldGenerateTwoRunsCommentary() {

        String commentary = generator.generate(
                ball(2, 0, "NONE", false)
        );

        assertTrue(commentary.contains("two runs"));
    }

    @Test
    void shouldGenerateThreeRunsCommentary() {

        String commentary = generator.generate(
                ball(3, 0, "NONE", false)
        );

        assertTrue(commentary.contains("three runs"));
    }

    @Test
    void shouldGenerateFourRunsCommentary() {

        String commentary = generator.generate(
                ball(4, 0, "NONE", false)
        );

        assertTrue(commentary.contains("Four runs"));
    }

    @Test
    void shouldGenerateSixRunsCommentary() {

        String commentary = generator.generate(
                ball(6, 0, "NONE", false)
        );

        assertTrue(commentary.contains("Six runs"));
    }

    @Test
    void shouldGenerateWicketCommentary() {

        String commentary = generator.generate(
                ball(0, 0, "NONE", true)
        );

        assertTrue(commentary.contains("Wicket!"));
        assertTrue(commentary.contains("Virat Kohli"));
        assertTrue(commentary.contains("is dismissed"));
    }

    @Test
    void shouldGenerateWideCommentary() {

        String commentary = generator.generate(
                ball(0, 1, "WIDE", false)
        );

        assertTrue(commentary.contains("Wide"));
        assertTrue(commentary.contains("1 run"));
    }

    @Test
    void shouldGenerateNoBallCommentary() {

        String commentary = generator.generate(
                ball(4, 1, "NO_BALL", false)
        );

        assertTrue(commentary.contains("No-ball"));
        assertTrue(commentary.contains("5 runs"));
    }

    @Test
    void shouldGenerateByeCommentary() {

        String commentary = generator.generate(
                ball(0, 2, "BYE", false)
        );

        assertTrue(commentary.contains("2 runs"));
        assertTrue(commentary.contains("byes"));
    }

    @Test
    void shouldGenerateLegByeCommentary() {

        String commentary = generator.generate(
                ball(0, 1, "LEG_BYE", false)
        );

        assertTrue(commentary.contains("leg byes"));
    }

    @Test
    void shouldPreserveExactScoreAndOvers() {

        String commentary = generator.generate(
                ball(4, 0, "NONE", false)
        );

        assertTrue(
                commentary.contains(
                        "Score: 84/2 (10.3 overs)."
                )
        );
    }

    @Test
    void shouldGenerateValidSingleLineCommentary() {

        String commentary = generator.generate(
                ball(6, 0, "NONE", false)
        );

        assertFalse(commentary.isBlank());
        assertTrue(commentary.length() <= 500);
        assertFalse(commentary.contains("\n"));
        assertFalse(commentary.contains("\r"));
    }

    private BallResponse ball(
            int batterRuns,
            int extraRuns,
            String extraType,
            boolean wicket
    ) {

        boolean legal =
                !extraType.equals("WIDE")
                        && !extraType.equals("NO_BALL");

        int legalBalls = legal ? 63 : 62;

        int score = 80 + batterRuns + extraRuns;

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
                extraRuns,
                batterRuns + extraRuns,
                extraType,
                legal,
                wicket,
                wicket ? "Virat Kohli" : null,
                score,
                wicket ? 3 : 2,
                legalBalls,
                legal ? "10.3" : "10.2",
                score * 6.0 / legalBalls,
                Instant.parse("2026-12-24T10:00:00Z")
        );
    }
}
