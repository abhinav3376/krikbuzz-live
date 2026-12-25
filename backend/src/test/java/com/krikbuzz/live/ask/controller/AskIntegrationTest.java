package com.krikbuzz.live.ask.controller;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.krikbuzz.live.ai.client.GeminiClient;
import com.krikbuzz.live.ai.exception.AiUnavailableException;
import com.krikbuzz.live.ai.quota.AiTaskType;

import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import com.krikbuzz.live.auth.service.JwtService;

import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import com.krikbuzz.live.match.service.BallProcessingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AskIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchCycleRepository matchCycleRepository;

    @Autowired
    private InningsRepository inningsRepository;

    @Autowired
    private OverRepository overRepository;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private BallProcessingService ballProcessingService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private GeminiClient geminiClient;

    private String matchId;

    private User user;

    private String token;

    @BeforeEach
    void setUp() {

        matchId = "ask-" + UUID.randomUUID();

        Match match = new Match(
                matchId,
                "India",
                "Australia",
                2
        );

        match.start();

        matchRepository.saveAndFlush(match);

        List<Player> players = new ArrayList<>();

        for (char side : new char[]{'A', 'B'}) {

            for (int i = 0; i < 11; i++) {

                PlayerRole role = i < 6
                        ? PlayerRole.BATTER
                        : PlayerRole.BOWLER;

                players.add(
                        new Player(
                                matchId,
                                "Player-" + side + "-" + i,
                                side,
                                role
                        )
                );
            }
        }

        playerRepository.saveAllAndFlush(players);

        MatchCycle cycle =
                matchCycleRepository.saveAndFlush(
                        new MatchCycle(matchId, 1)
                );

        Innings first = new Innings(
                cycle.getId(),
                1,
                'A'
        );

        first.start();

        inningsRepository.saveAndFlush(first);

        inningsRepository.saveAndFlush(
                new Innings(
                        cycle.getId(),
                        2,
                        'B'
                )
        );

        overRepository.saveAndFlush(
                new Over(first.getId(), 1)
        );

        user = userRepository.saveAndFlush(
                new User(
                        "Ask Integration Fan",
                        "ask-" + UUID.randomUUID()
                                + "@example.com",
                        passwordEncoder.encode(
                                "TestPassword@123"
                        )
                )
        );

        token = jwtService.generateToken(user);
    }

    private ResultActions ask(String question)
            throws Exception {

        return askMatch(matchId, question);
    }

    private ResultActions askMatch(
            String requestedMatchId,
            String question
    ) throws Exception {

        return mockMvc.perform(
                post(
                        "/api/matches/{matchId}/ask",
                        requestedMatchId
                )
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
                        .contentType(
                                MediaType.APPLICATION_JSON
                        )
                        .content(
                                objectMapper.writeValueAsString(
                                        Map.of(
                                                "question",
                                                question
                                        )
                                )
                        )
        );
    }

    private Ball deliver(int runs) {

        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        runs,
                        0,
                        ExtraType.NONE,
                        false
                )
        );
    }

    private Ball extra(
            int batterRuns,
            int extraRuns,
            ExtraType extraType
    ) {

        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        batterRuns,
                        extraRuns,
                        extraType,
                        false
                )
        );
    }

    private Ball wicket() {

        return ballProcessingService.processDelivery(
                matchId,
                new DeliveryOutcome(
                        0,
                        0,
                        ExtraType.NONE,
                        true
                )
        );
    }

    private String playerName(Long playerId) {

        return playerRepository.findById(playerId)
                .orElseThrow()
                .getName();
    }

    private void mockClassification(
            String intent,
            String playerName
    ) throws Exception {

        String playerJson = playerName == null

                ? "null"

                : objectMapper.writeValueAsString(
                playerName
        );

        String response =
                "{\"intent\":\""
                        + intent
                        + "\",\"playerName\":"
                        + playerJson
                        + "}";

        when(geminiClient.generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        )).thenReturn(response);
    }

    @Test
    void shouldRejectUnauthenticatedRequest()
            throws Exception {

        mockMvc.perform(
                        post(
                                "/api/matches/{matchId}/ask",
                                matchId
                        )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        "{\"question\":\"score\"}"
                                )
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldAllowAuthenticatedFan()
            throws Exception {

        ask("score")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer").isString()
                );

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldAllowAuthenticatedAdmin()
            throws Exception {

        jdbcTemplate.update(
                "UPDATE users SET role = 'ADMIN' WHERE id = ?",
                user.getId()
        );

        ask("score")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer").isString()
                );
    }

    @Test
    void shouldRejectUnknownMatch()
            throws Exception {

        askMatch(
                "unknown-" + UUID.randomUUID(),
                "score"
        )
                .andExpect(status().isNotFound());

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldRejectBlankQuestion()
            throws Exception {

        ask("   ")
                .andExpect(status().isBadRequest());

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldRejectOversizedQuestion()
            throws Exception {

        ask("a".repeat(301))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldRejectMissingQuestion()
            throws Exception {

        mockMvc.perform(
                        post(
                                "/api/matches/{matchId}/ask",
                                matchId
                        )
                                .header(
                                        "Authorization",
                                        "Bearer " + token
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldEnforceRateLimit()
            throws Exception {

        for (int i = 0; i < 5; i++) {

            ask("score")
                    .andExpect(status().isOk());
        }

        ask("score")
                .andExpect(
                        status().isTooManyRequests()
                );

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldReturnExactPersistedScore()
            throws Exception {

        deliver(4);

        deliver(6);

        wicket();

        ask("score")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "India is 10/1"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "0.3 overs"
                                        )
                                )
                );

        verifyNoInteractions(geminiClient);
    }

    @Test
    void shouldReturnCorrectRunRate()
            throws Exception {

        deliver(4);

        deliver(2);

        deliver(0);

        ask("run rate")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "12.00 runs per over"
                                        )
                                )
                );
    }

    @Test
    void shouldReturnCorrectBoundaries()
            throws Exception {

        deliver(4);

        deliver(6);

        deliver(4);

        ask("total boundaries")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "3 boundaries"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "2 fours and 1 sixes"
                                        )
                                )
                );
    }

    @Test
    void shouldCalculateExtrasAndLegalDeliveries()
            throws Exception {

        deliver(4);

        extra(0, 1, ExtraType.WIDE);

        extra(0, 1, ExtraType.NO_BALL);

        extra(0, 2, ExtraType.BYE);

        extra(0, 2, ExtraType.LEG_BYE);

        ask("total extras")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "6 extra runs"
                                        )
                                )
                );

        ask("score")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "India is 10/0"
                                        )
                                )
                );

        ask("current overs")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "3 legal deliveries"
                                        )
                                )
                );
    }

    @Test
    void shouldReturnGroundedPlayerBattingStatistics()
            throws Exception {

        Ball first = deliver(4);

        String batter = playerName(
                first.getBatterId()
        );

        deliver(6);

        deliver(2);

        mockClassification(
                "PLAYER_BATTING_STATS",
                batter
        );

        ask("Show batting figures for " + batter)
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "12 runs from 3 balls"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "400.00"
                                        )
                                )
                );

        verify(geminiClient).generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        );
    }

    @Test
    void shouldReturnGroundedPlayerBowlingStatistics()
            throws Exception {

        Ball first = deliver(4);

        String bowler = playerName(
                first.getBowlerId()
        );

        extra(0, 1, ExtraType.WIDE);

        extra(0, 1, ExtraType.NO_BALL);

        extra(0, 2, ExtraType.BYE);

        extra(0, 2, ExtraType.LEG_BYE);

        wicket();

        mockClassification(
                "PLAYER_BOWLING_STATS",
                bowler
        );

        ask("Show bowling figures for " + bowler)
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "1 wickets for 6 runs"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "0.4 overs"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "9.00"
                                        )
                                )
                );
    }

    @Test
    void shouldReturnLatestDelivery()
            throws Exception {

        deliver(4);

        deliver(6);

        ask("last ball")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "6 batter runs"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "10/0"
                                        )
                                )
                );
    }

    @Test
    void shouldReturnLastCompletedOver()
            throws Exception {

        for (int i = 0; i < 6; i++) {

            deliver(2);
        }

        ask("last over")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "12 runs"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "over 1"
                                        )
                                )
                );
    }

    @Test
    void shouldCalculateChaseStatistics()
            throws Exception {

        for (int i = 0; i < 12; i++) {

            deliver(1);
        }

        deliver(4);

        deliver(2);

        ask("target")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "13 runs to win"
                                        )
                                )
                );

        ask("runs required")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "7 runs from 10"
                                        )
                                )
                );

        ask("required run rate")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "4.20 runs per over"
                                        )
                                )
                );
    }

    @Test
    void shouldExcludePreviousMatchCycle()
            throws Exception {

        deliver(4);

        for (int i = 0; i < 11; i++) {

            deliver(0);
        }

        deliver(6);

        deliver(2);

        ask("score")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "India is 2/0"
                                        )
                                )
                )
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "Match cycle 2"
                                        )
                                )
                );

        ask("total boundaries")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "0 boundaries"
                                        )
                                )
                );
    }

    @Test
    void shouldRefuseUnsupportedQuestion()
            throws Exception {

        mockClassification(
                "UNSUPPORTED",
                null
        );

        ask("Who will definitely win tomorrow?")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "recorded data"
                                        )
                                )
                );
    }

    @Test
    void shouldRejectInventedPlayer()
            throws Exception {

        mockClassification(
                "PLAYER_RUNS",
                "Nonexistent Player"
        );

        ask("How many runs has an unknown player scored?")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "recorded data"
                                        )
                                )
                );
    }

    @Test
    void shouldHandleAiUnavailable()
            throws Exception {

        when(geminiClient.generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        )).thenThrow(
                new AiUnavailableException(
                        "Provider quota exceeded",
                        429
                )
        );

        ask("Tell me how the batting side is performing")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "temporarily unavailable"
                                        )
                                )
                );

        ask("score")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "India is 0/0"
                                        )
                                )
                );

        verify(geminiClient, times(1)).generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        );
    }

    @Test
    void shouldRejectAiGeneratedStatistics()
            throws Exception {

        when(geminiClient.generate(
                eq(AiTaskType.ASK_MATCH),
                anyString(),
                anyString(),
                eq(512)
        )).thenReturn("""
                {
                    "intent": "CURRENT_SCORE",
                    "playerName": null,
                    "score": 999
                }
                """);

        ask("Tell me the latest match position")
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.answer")
                                .value(
                                        containsString(
                                                "recorded data"
                                        )
                                )
                );
    }
}