
package com.krikbuzz.live.ai.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "krikbuzz.ai")
public class AiProperties {

    private boolean enabled = false;

    private String apiKey = "";

    private String model = "gemini-3.1-flash-lite";

    private int timeoutSeconds = 10;

    @PostConstruct
    public void validate() {

        if (timeoutSeconds < 1 || timeoutSeconds > 60) {
            throw new IllegalStateException(
                    "AI timeout must be between 1 and 60 seconds"
            );
        }

        if (model == null
                || !model.matches("[a-zA-Z0-9._-]+")) {
            throw new IllegalStateException(
                    "Invalid AI model configuration"
            );
        }

        if (enabled && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalStateException(
                    "Gemini API key is required when AI is enabled"
            );
        }
    }
}
