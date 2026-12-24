
package com.krikbuzz.live.ai.config;

import com.krikbuzz.live.ai.quota.AiTaskType;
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

    private String backgroundModel =
            "gemini-3.5-flash-lite";

    private int timeoutSeconds = 10;

    private int interactiveRequestsPerMinute = 12;

    private int backgroundRequestsPerMinute = 12;

    private int interactiveTokensPerMinute = 200000;

    private int backgroundTokensPerMinute = 200000;

    private int interactiveRequestsPerDay = 450;

    private int backgroundRequestsPerDay = 450;

    private int moderationDailyBudget = 300;

    private int askDailyBudget = 150;

    private int commentaryDailyBudget = 400;

    private int summaryDailyBudget = 50;

    private int maxConcurrentRequests = 4;

    private int maxBackgroundConcurrentRequests = 2;

    private int providerCooldownSeconds = 60;

    public String getModelFor(AiTaskType taskType) {

        return taskType.isInteractive()
                ? model
                : backgroundModel;
    }

    public int getRequestsPerMinuteFor(
            AiTaskType taskType
    ) {

        return taskType.isInteractive()
                ? interactiveRequestsPerMinute
                : backgroundRequestsPerMinute;
    }

    public int getTokensPerMinuteFor(
            AiTaskType taskType
    ) {

        return taskType.isInteractive()
                ? interactiveTokensPerMinute
                : backgroundTokensPerMinute;
    }

    public int getRequestsPerDayFor(
            AiTaskType taskType
    ) {

        return taskType.isInteractive()
                ? interactiveRequestsPerDay
                : backgroundRequestsPerDay;
    }

    public int getDailyBudgetFor(
            AiTaskType taskType
    ) {

        return switch (taskType) {
            case MODERATION -> moderationDailyBudget;
            case ASK_MATCH -> askDailyBudget;
            case COMMENTARY -> commentaryDailyBudget;
            case INNINGS_SUMMARY -> summaryDailyBudget;
        };
    }

    @PostConstruct
    public void validate() {

        if (timeoutSeconds < 1 || timeoutSeconds > 60) {
            throw new IllegalStateException(
                    "AI timeout must be between 1 and 60 seconds"
            );
        }

        validateModel(model);
        validateModel(backgroundModel);

        if (enabled && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalStateException(
                    "Gemini API key is required when AI is enabled"
            );
        }

        validatePositive(
                interactiveRequestsPerMinute,
                "Interactive requests per minute"
        );

        validatePositive(
                backgroundRequestsPerMinute,
                "Background requests per minute"
        );

        validatePositive(
                interactiveTokensPerMinute,
                "Interactive tokens per minute"
        );

        validatePositive(
                backgroundTokensPerMinute,
                "Background tokens per minute"
        );

        validatePositive(
                interactiveRequestsPerDay,
                "Interactive requests per day"
        );

        validatePositive(
                backgroundRequestsPerDay,
                "Background requests per day"
        );

        validatePositive(
                moderationDailyBudget,
                "Moderation daily budget"
        );

        validatePositive(
                askDailyBudget,
                "Ask Match daily budget"
        );

        validatePositive(
                commentaryDailyBudget,
                "Commentary daily budget"
        );

        validatePositive(
                summaryDailyBudget,
                "Summary daily budget"
        );

        if ((long) moderationDailyBudget + askDailyBudget
                > interactiveRequestsPerDay) {

            throw new IllegalStateException(
                    "Interactive task budgets exceed the daily limit"
            );
        }

        if ((long) commentaryDailyBudget + summaryDailyBudget
                > backgroundRequestsPerDay) {

            throw new IllegalStateException(
                    "Background task budgets exceed the daily limit"
            );
        }

        if (model.equals(backgroundModel)) {

            throw new IllegalStateException(
                    "Interactive and background models must be distinct"
            );
        }

        if (maxConcurrentRequests < 2
                || maxConcurrentRequests > 32) {

            throw new IllegalStateException(
                    "AI concurrency must be between 2 and 32"
            );
        }

        if (maxBackgroundConcurrentRequests < 1
                || maxBackgroundConcurrentRequests
                >= maxConcurrentRequests) {

            throw new IllegalStateException(
                    "Background concurrency must reserve interactive capacity"
            );
        }

        if (providerCooldownSeconds < 1
                || providerCooldownSeconds > 3600) {

            throw new IllegalStateException(
                    "Provider cooldown must be between 1 and 3600 seconds"
            );
        }
    }

    private void validateModel(String modelName) {

        if (modelName == null
                || !modelName.matches("[a-zA-Z0-9._-]+")) {

            throw new IllegalStateException(
                    "Invalid AI model configuration"
            );
        }
    }

    private void validatePositive(
            int value,
            String propertyName
    ) {

        if (value < 1) {

            throw new IllegalStateException(
                    propertyName + " must be positive"
            );
        }
    }
}
