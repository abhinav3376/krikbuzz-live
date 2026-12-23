package com.krikbuzz.live.websocket;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class WebSocketHandshakeIntegrationTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private WebSocket connect(
            String query,
            String origin) throws Exception {

        WebSocket.Builder builder = client
                .newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5));

        if (origin != null) {
            builder.header("Origin", origin);
        }

        return builder.buildAsync(
                URI.create(
                        "ws://localhost:" + port + "/ws?" + query
                ),
                new WebSocket.Listener() {}
        ).get(10, TimeUnit.SECONDS);
    }

    private void assertAccepted(
            String query,
            String origin) throws Exception {

        WebSocket socket = connect(query, origin);

        try {
            assertFalse(socket.isInputClosed());
            assertFalse(socket.isOutputClosed());
        } finally {
            try {
                socket.sendClose(
                        WebSocket.NORMAL_CLOSURE,
                        "Test completed"
                ).get(5, TimeUnit.SECONDS);
            } finally {
                socket.abort();
            }
        }
    }

    private void assertRejected(
            String query,
            String origin,
            int expectedStatus) {

        ExecutionException exception = assertThrows(
                ExecutionException.class,
                () -> {
                    WebSocket socket = connect(query, origin);
                    socket.abort();
                }
        );

        WebSocketHandshakeException handshakeException =
                assertInstanceOf(
                        WebSocketHandshakeException.class,
                        exception.getCause()
                );

        assertEquals(
                expectedStatus,
                handshakeException.getResponse().statusCode()
        );
    }

    @Test
    void acceptsValidMatchAndSequence() throws Exception {
        assertAccepted("matchId=demo&since=0", null);
    }

    @Test
    void acceptsMissingSince() throws Exception {
        assertAccepted("matchId=demo", null);
    }

    @Test
    void acceptsAllowedOrigin() throws Exception {
        assertAccepted(
                "matchId=demo&since=0",
                "http://localhost:5173"
        );
    }

    @Test
    void rejectsUnknownMatch() {
        assertRejected(
                "matchId=unknown-match&since=0",
                null,
                404
        );
    }

    @Test
    void rejectsMissingMatchId() {
        assertRejected("since=0", null, 400);
    }

    @Test
    void rejectsEmptyMatchId() {
        assertRejected("matchId=&since=0", null, 400);
    }

    @Test
    void rejectsNegativeSequence() {
        assertRejected("matchId=demo&since=-1", null, 400);
    }

    @Test
    void rejectsNonNumericSequence() {
        assertRejected("matchId=demo&since=abc", null, 400);
    }

    @Test
    void rejectsOverflowingSequence() {
        assertRejected(
                "matchId=demo&since=9223372036854775808",
                null,
                400
        );
    }

    @Test
    void rejectsDuplicateMatchId() {
        assertRejected(
                "matchId=demo&matchId=demo&since=0",
                null,
                400
        );
    }

    @Test
    void rejectsDuplicateSince() {
        assertRejected(
                "matchId=demo&since=0&since=1",
                null,
                400
        );
    }

    @Test
    void rejectsFutureSequence() {
        assertRejected(
                "matchId=demo&since=9223372036854775807",
                null,
                400
        );
    }

    @Test
    void rejectsUnapprovedOrigin() {
        assertRejected(
                "matchId=demo&since=0",
                "https://unapproved.example",
                403
        );
    }
}