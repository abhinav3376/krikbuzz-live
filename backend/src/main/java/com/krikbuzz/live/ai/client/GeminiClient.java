
package com.krikbuzz.live.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.config.AiProperties;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiQuotaManager;
import com.krikbuzz.live.ai.quota.AiTaskType;
import com.krikbuzz.live.ai.quota.AiTokenEstimator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Semaphore;

@Slf4j
@Component
public class GeminiClient {

    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final AiQuotaManager quotaManager;
    private final AiTokenEstimator tokenEstimator;
    private final HttpClient httpClient;

    private final Semaphore concurrencyLimiter;
    private final Semaphore backgroundLimiter;

    public GeminiClient(
            AiProperties properties,
            ObjectMapper objectMapper,
            AiQuotaManager quotaManager,
            AiTokenEstimator tokenEstimator
    ) {

        this.properties = properties;
        this.objectMapper = objectMapper;
        this.quotaManager = quotaManager;
        this.tokenEstimator = tokenEstimator;

        this.concurrencyLimiter = new Semaphore(
                properties.getMaxConcurrentRequests()
        );

        this.backgroundLimiter = new Semaphore(
                properties.getMaxBackgroundConcurrentRequests()
        );

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public String generate(
            String systemInstruction,
            String prompt,
            int maxOutputTokens
    ) {

        return generate(
                AiTaskType.MODERATION,
                systemInstruction,
                prompt,
                maxOutputTokens
        );
    }

    public String generate(
            AiTaskType taskType,
            String systemInstruction,
            String prompt,
            int maxOutputTokens
    ) {

        Objects.requireNonNull(taskType);

        if (!properties.isEnabled()) {

            throw new AiUnavailableException(
                    "AI functionality is disabled"
            );
        }

        int reservedTokens = tokenEstimator.estimate(
                systemInstruction,
                prompt,
                maxOutputTokens
        );

        boolean background = !taskType.isInteractive();

        boolean backgroundAcquired = false;
        boolean concurrencyAcquired = false;

        long startTime = System.nanoTime();

        try {

            if (background) {

                backgroundAcquired =
                        backgroundLimiter.tryAcquire();

                if (!backgroundAcquired) {

                    throw new AiUnavailableException(
                            "Background AI capacity is currently busy"
                    );
                }
            }

            concurrencyAcquired =
                    concurrencyLimiter.tryAcquire();

            if (!concurrencyAcquired) {

                throw new AiUnavailableException(
                        "AI service is currently busy"
                );
            }

            String model =
                    properties.getModelFor(taskType);

            Map<String, Object> requestBody = Map.of(
                    "systemInstruction", Map.of(
                            "parts", List.of(
                                    Map.of(
                                            "text",
                                            systemInstruction
                                    )
                            )
                    ),
                    "contents", List.of(
                            Map.of(
                                    "role", "user",
                                    "parts", List.of(
                                            Map.of("text", prompt)
                                    )
                            )
                    ),
                    "generationConfig", Map.of(
                            "temperature", 0.2,
                            "maxOutputTokens", maxOutputTokens
                    )
            );

            String jsonBody =
                    objectMapper.writeValueAsString(requestBody);

            URI uri = URI.create(
                    BASE_URL + model + ":generateContent"
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .timeout(Duration.ofSeconds(
                            properties.getTimeoutSeconds()
                    ))
                    .header(
                            "Content-Type",
                            "application/json"
                    )
                    .header(
                            "Accept",
                            "application/json"
                    )
                    .header(
                            "x-goog-api-key",
                            properties.getApiKey()
                    )
                    .POST(
                            HttpRequest.BodyPublishers
                                    .ofString(jsonBody)
                    )
                    .build();

            quotaManager.reserve(
                    taskType,
                    reservedTokens
            );

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            int status = response.statusCode();

            if (status == 429) {

                try {

                    quotaManager.activateCooldown(taskType);

                } catch (RuntimeException exception) {

                    log.error(
                            "Unable to persist AI provider cooldown: model={}",
                            model
                    );
                }

                log.warn(
                        "AI provider rate limit reached: task={}, model={}",
                        taskType,
                        model
                );

                throw new AiUnavailableException(
                        "AI provider rate limit reached",
                        status
                );
            }

            if (status != 200) {

                throw new AiUnavailableException(
                        "AI provider request failed",
                        status
                );
            }

            String generatedText =
                    extractText(response.body());

            log.debug(
                    "AI request completed: task={}, model={}, reservedTokens={}, elapsedMs={}",
                    taskType,
                    model,
                    reservedTokens,
                    elapsedMilliseconds(startTime)
            );

            return generatedText;

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new AiUnavailableException(
                    "AI request was interrupted",
                    exception
            );

        } catch (IOException exception) {

            throw new AiUnavailableException(
                    "Unable to communicate with AI provider",
                    exception
            );

        } finally {

            if (concurrencyAcquired) {
                concurrencyLimiter.release();
            }

            if (backgroundAcquired) {
                backgroundLimiter.release();
            }
        }
    }

    private String extractText(String responseBody)
            throws IOException {

        JsonNode root =
                objectMapper.readTree(responseBody);

        JsonNode candidate =
                root.path("candidates").path(0);

        if (candidate.isMissingNode()) {

            throw new AiUnavailableException(
                    "AI provider returned no response"
            );
        }

        String finishReason =
                candidate.path("finishReason").asText();

        if (!"STOP".equals(finishReason)) {

            throw new AiUnavailableException(
                    "AI response was incomplete or blocked"
            );
        }

        JsonNode parts = candidate
                .path("content")
                .path("parts");

        StringBuilder result = new StringBuilder();

        for (JsonNode part : parts) {

            if (!part.path("thought").asBoolean(false)
                    && part.path("text").isTextual()) {

                if (!result.isEmpty()) {
                    result.append(" ");
                }

                result.append(
                        part.path("text").asText()
                );
            }
        }

        String generatedText =
                result.toString().strip();

        if (generatedText.isBlank()) {

            throw new AiUnavailableException(
                    "AI provider returned empty content"
            );
        }

        return generatedText;
    }

    private long elapsedMilliseconds(long startTime) {

        return (System.nanoTime() - startTime)
                / 1_000_000;
    }
}
