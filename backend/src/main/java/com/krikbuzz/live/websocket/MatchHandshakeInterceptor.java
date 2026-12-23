package com.krikbuzz.live.websocket;

import com.krikbuzz.live.match.repository.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class MatchHandshakeInterceptor
        implements HandshakeInterceptor {

    private final MatchRepository matchRepository;

    public static final String MATCH_ID = "matchId";
    public static final String SINCE = "since";

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {

        var parameters = UriComponentsBuilder
                .fromUri(request.getURI())
                .build()
                .getQueryParams();

        List<String> matchIds = parameters.get(MATCH_ID);
        List<String> sinceValues = parameters.get(SINCE);

        if (matchIds == null || matchIds.size() != 1) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        String matchId = matchIds.getFirst();

        if (matchId == null
                || matchId.isBlank()
                || !matchId.matches("[a-zA-Z0-9_-]{1,64}")) {

            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        long since = 0;

        if (sinceValues != null) {

            if (sinceValues.size() != 1) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            String value = sinceValues.getFirst();

            if (value == null || !value.matches("[0-9]+")) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            try {
                since = Long.parseLong(value);
            } catch (NumberFormatException exception) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
        }

        var match = matchRepository.findById(matchId);

        if (match.isEmpty()) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }

        if (since > match.get().getLastSeq()) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        attributes.put(MATCH_ID, matchId);
        attributes.put(SINCE, since);

        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {
    }
}