package com.krikbuzz.live.config;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class SecurityHttpIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void healthEndpointShouldRemainPublic() {

        ResponseEntity<JsonNode> response =
                restTemplate.getForEntity(
                        "/api/health",
                        JsonNode.class
                );

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(response.getBody()).isNotNull();

        assertThat(response.getBody().path("status").asText())
                .isEqualTo("ok");
    }

    @Test
    void negativeSequenceShouldReturnBadRequest() {

        assertError(
                "/api/matches/demo/balls?since=-1",
                HttpStatus.BAD_REQUEST
        );
    }

    @Test
    void invalidSequenceShouldReturnBadRequest() {

        assertError(
                "/api/matches/demo/balls?since=abc",
                HttpStatus.BAD_REQUEST
        );
    }

    @Test
    void unknownMatchShouldReturnNotFound() {

        assertError(
                "/api/matches/unknown/balls",
                HttpStatus.NOT_FOUND
        );
    }

    @Test
    void protectedEndpointShouldRejectAnonymousRequests() {

        ResponseEntity<String> response =
                restTemplate.getForEntity(
                        "/api/private",
                        String.class
                );

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(response.getHeaders()
                .getFirst("WWW-Authenticate"))
                .isEqualTo("Bearer");
    }

    @Test
    void directErrorEndpointShouldRejectAnonymousRequests() {

        ResponseEntity<String> response =
                restTemplate.getForEntity(
                        "/error",
                        String.class
                );

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(response.getHeaders()
                .getFirst("WWW-Authenticate"))
                .isEqualTo("Bearer");
    }

    private void assertError(
            String path,
            HttpStatus expectedStatus
    ) {

        ResponseEntity<JsonNode> response =
                restTemplate.getForEntity(
                        path,
                        JsonNode.class
                );

        assertThat(response.getStatusCode())
                .isEqualTo(expectedStatus);

        JsonNode body = response.getBody();

        assertThat(body).isNotNull();

        assertThat(body.path("status").asInt())
                .isEqualTo(expectedStatus.value());

        assertThat(body.has("trace")).isFalse();

        assertThat(body.has("exception")).isFalse();

        assertThat(body.has("message")).isFalse();
    }
}