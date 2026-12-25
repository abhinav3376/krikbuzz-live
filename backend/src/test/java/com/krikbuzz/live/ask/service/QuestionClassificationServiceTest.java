
package com.krikbuzz.live.ask.service;

import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ask.dto.AskIntent;
import com.krikbuzz.live.ask.dto.ClassifiedQuestion;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QuestionClassificationServiceTest {

    private final AiQuestionClassifier aiClassifier =
            mock(AiQuestionClassifier.class);

    private final QuestionClassificationService service =
            new QuestionClassificationService(
                    new RuleBasedQuestionClassifier(),
                    new PlayerQuestionClassifier(),
                    aiClassifier
            );

    private final List<String> roster = List.of(
            "Virat Kohli",
            "Jasprit Bumrah",
            "Mitchell Starc",
            "Mitchell Marsh"
    );

    @Test
    void shouldUseGeneralClassifierWithoutAi() {

        ClassifiedQuestion result = service.classify(
                "What is the current score?",
                roster
        );

        assertEquals(AskIntent.CURRENT_SCORE, result.intent());

        verifyNoInteractions(aiClassifier);
    }

    @Test
    void shouldClassifyPlayerRunsWithoutAi() {

        ClassifiedQuestion result = service.classify(
                "How many runs has Virat Kohli scored?",
                roster
        );

        assertEquals(AskIntent.PLAYER_RUNS, result.intent());

        assertEquals("Virat Kohli", result.playerName());

        verifyNoInteractions(aiClassifier);
    }

    @Test
    void shouldClassifyPlayerWicketsWithoutAi() {

        ClassifiedQuestion result = service.classify(
                "How many wickets has Bumrah taken?",
                roster
        );

        assertEquals(AskIntent.PLAYER_WICKETS, result.intent());

        assertEquals("Jasprit Bumrah", result.playerName());

        verifyNoInteractions(aiClassifier);
    }

    @Test
    void shouldRejectUnknownPlayerWithoutAi() {

        ClassifiedQuestion result = service.classify(
                "How many runs has Unknown Player scored?",
                roster
        );

        assertEquals(AskIntent.UNSUPPORTED, result.intent());

        verifyNoInteractions(aiClassifier);
    }

    @Test
    void shouldRejectAmbiguousPlayerWithoutAi() {

        ClassifiedQuestion result = service.classify(
                "Mitchell wickets",
                roster
        );

        assertEquals(AskIntent.UNSUPPORTED, result.intent());

        verifyNoInteractions(aiClassifier);
    }

    @Test
    void shouldDelegateComplexQuestionToAi() {

        String question = "Show batting figures for Kohli";

        ClassifiedQuestion expected =
                ClassifiedQuestion.forPlayer(
                        AskIntent.PLAYER_BATTING_STATS,
                        "Virat Kohli"
                );

        when(aiClassifier.classify(question, roster))
                .thenReturn(expected);

        ClassifiedQuestion result =
                service.classify(question, roster);

        assertEquals(expected, result);

        verify(aiClassifier).classify(question, roster);
    }

    @Test
    void shouldPropagateAiUnavailableException() {

        String question = "Describe the batting performance";

        when(aiClassifier.classify(question, roster))
                .thenThrow(
                        new AiUnavailableException(
                                "Provider unavailable"
                        )
                );

        assertThrows(
                AiUnavailableException.class,
                () -> service.classify(question, roster)
        );
    }

    @Test
    void shouldPreserveAiUnsupportedResponse() {

        String question = "What is the capital of France?";

        when(aiClassifier.classify(question, roster))
                .thenReturn(
                        ClassifiedQuestion.unsupported()
                );

        ClassifiedQuestion result =
                service.classify(question, roster);

        assertEquals(AskIntent.UNSUPPORTED, result.intent());

        verify(aiClassifier).classify(question, roster);
    }
}
