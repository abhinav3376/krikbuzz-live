
package com.krikbuzz.live.ai.quota;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class AiTokenEstimator {

    private static final int REQUEST_OVERHEAD = 256;

    public int estimate(
            String systemInstruction,
            String prompt,
            int maxOutputTokens
    ) {

        if (systemInstruction == null
                || systemInstruction.isBlank()
                || prompt == null
                || prompt.isBlank()) {

            throw new IllegalArgumentException(
                    "AI instructions and prompt are required"
            );
        }

        if (maxOutputTokens < 1
                || maxOutputTokens > 2048) {

            throw new IllegalArgumentException(
                    "Invalid AI output token limit"
            );
        }

        long systemBytes = systemInstruction
                .getBytes(StandardCharsets.UTF_8)
                .length;

        long promptBytes = prompt
                .getBytes(StandardCharsets.UTF_8)
                .length;

        long estimatedTokens =
                systemBytes
                        + promptBytes
                        + maxOutputTokens
                        + REQUEST_OVERHEAD;

        if (estimatedTokens > Integer.MAX_VALUE) {

            throw new IllegalArgumentException(
                    "AI request is too large"
            );
        }

        return (int) estimatedTokens;
    }
}
