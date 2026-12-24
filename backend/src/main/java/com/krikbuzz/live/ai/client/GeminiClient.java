
package com.krikbuzz.live.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.config.AiProperties;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;

@Component
public class GeminiClient {

    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Semaphore concurrencyLimiter = new Semaphore(4);

    public GeminiClient(
            AiProperties properties,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public String generate(
            String systemInstruction,
            String prompt,
            int maxOutputTokens
    ) {

        if (!properties.isEnabled()) {
            throw new AiUnavailableException(
                    "AI functionality is disabled"
            );
        }

        if (systemInstruction == null
                || systemInstruction.isBlank()
                || prompt == null
                || prompt.isBlank()) {
            throw new IllegalArgumentException(
                    "AI instructions and prompt are required"
            );
        }

        if (maxOutputTokens < 1 || maxOutputTokens > 2048) {
            throw new IllegalArgumentException(
                    "Invalid AI output token limit"
            );
        }

        if (!concurrencyLimiter.tryAcquire()) {
            throw new AiUnavailableException(
                    "AI service is currently busy"
            );
        }

        try {

            Map<String, Object> requestBody = Map.of(
                    "systemInstruction", Map.of(
                            "parts", List.of(
                                    Map.of("text", systemInstruction)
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
                    BASE_URL
                            + properties.getModel()
                            + ":generateContent"
            );

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .timeout(Duration.ofSeconds(
                            properties.getTimeoutSeconds()
                    ))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("x-goog-api-key", properties.getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new AiUnavailableException(
                        "AI provider request failed",
                        response.statusCode()
                );
            }

            return extractText(response.body());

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

            concurrencyLimiter.release();
        }
    }

    private String extractText(String responseBody)
            throws IOException {

        JsonNode root = objectMapper.readTree(responseBody);

        JsonNode candidate = root.path("candidates").path(0);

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

                result.append(part.path("text").asText());
            }
        }

        String generatedText = result.toString().strip();

        if (generatedText.isBlank()) {
            throw new AiUnavailableException(
                    "AI provider returned empty content"
            );
        }

        return generatedText;
    }
}
