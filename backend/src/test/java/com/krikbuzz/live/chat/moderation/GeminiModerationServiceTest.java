
package com.krikbuzz.live.chat.moderation;

import com.krikbuzz.live.ai.client.GeminiClient;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GeminiModerationServiceTest {

    private GeminiClient geminiClient;
    private GeminiModerationService moderationService;

    @BeforeEach
    void setUp() {
        geminiClient = mock(GeminiClient.class);
        moderationService =
                new GeminiModerationService(geminiClient);
    }

    @Test
    void allowsNormalCricketMessage() {
        when(geminiClient.generate(
                anyString(), anyString(), anyInt()
        )).thenReturn("ALLOW");

        ModerationDecision decision =
                moderationService.moderate(
                        "India played brilliantly today"
                );

        assertTrue(decision.allowed());
        assertNull(decision.reason());
    }

    @Test
    void blocksMessageClassifiedAsAbusive() {
        when(geminiClient.generate(
                anyString(), anyString(), anyInt()
        )).thenReturn("BLOCK");

        ModerationDecision decision =
                moderationService.moderate(
                        "You are a worthless idiot"
                );

        assertFalse(decision.allowed());
        assertNotNull(decision.reason());
    }

    @Test
    void handlesWhitespaceAndLowercaseResponse() {
        when(geminiClient.generate(
                anyString(), anyString(), anyInt()
        )).thenReturn("  allow\n");

        assertTrue(
                moderationService.moderate(
                        "What a fantastic six!"
                ).allowed()
        );
    }

    @Test
    void rejectsUnexpectedAiResponse() {
        when(geminiClient.generate(
                anyString(), anyString(), anyInt()
        )).thenReturn("UNKNOWN");

        assertThrows(
                ModerationUnavailableException.class,
                () -> moderationService.moderate("Great match")
        );
    }

    @Test
    void failsClosedWhenProviderQuotaIsExceeded() {
        when(geminiClient.generate(
                anyString(), anyString(), anyInt()
        )).thenThrow(
                new AiUnavailableException(
                        "Provider quota exceeded", 429
                )
        );

        assertThrows(
                ModerationUnavailableException.class,
                () -> moderationService.moderate("Great innings")
        );
    }

    @Test
    void failsClosedWhenProviderIsUnavailable() {
        when(geminiClient.generate(
                anyString(), anyString(), anyInt()
        )).thenThrow(
                new AiUnavailableException(
                        "Provider unavailable", 503
                )
        );

        assertThrows(
                ModerationUnavailableException.class,
                () -> moderationService.moderate("Great bowling")
        );
    }

    @Test
    void rejectsBlankMessageWithoutCallingAi() {
        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.moderate("   ")
        );

        verifyNoInteractions(geminiClient);
    }

    @Test
    void rejectsNullMessageWithoutCallingAi() {
        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.moderate(null)
        );

        verifyNoInteractions(geminiClient);
    }

    @Test
    void forwardsOriginalMessageToAi() {
        String message = "Kya zabardast batting hai!";

        when(geminiClient.generate(
                anyString(), eq(message), eq(128)
        )).thenReturn("ALLOW");

        assertTrue(
                moderationService.moderate(message).allowed()
        );

        verify(geminiClient).generate(
                anyString(), eq(message), eq(128)
        );
    }
}
