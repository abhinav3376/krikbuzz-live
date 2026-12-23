package com.krikbuzz.live.match.controller;

import com.krikbuzz.live.match.entity.ExtraType;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import com.krikbuzz.live.match.service.BallProcessingService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MatchControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BallProcessingService ballProcessingService;

    private void createDeliveries() {

        ballProcessingService.processDelivery(
                "demo",
                new DeliveryOutcome(
                        1, 0, ExtraType.NONE, false)
        );

        ballProcessingService.processDelivery(
                "demo",
                new DeliveryOutcome(
                        4, 0, ExtraType.NONE, false)
        );

        ballProcessingService.processDelivery(
                "demo",
                new DeliveryOutcome(
                        0, 1, ExtraType.WIDE, false)
        );
    }

    @Test
    void shouldReturnAvailableMatches() throws Exception {

        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("demo"))
                .andExpect(jsonPath("$[0].teamA").value("India"))
                .andExpect(jsonPath("$[0].teamB").value("Australia"))
                .andExpect(jsonPath("$[0].status").value("LIVE"));
    }

    @Test
    void shouldReturnUpdatedScoreboard() throws Exception {

        createDeliveries();

        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lastSeq").value(3))
                .andExpect(jsonPath("$[0].runs").value(6))
                .andExpect(jsonPath("$[0].wickets").value(0))
                .andExpect(jsonPath("$[0].legalBalls").value(2))
                .andExpect(jsonPath("$[0].overs").value("0.2"))
                .andExpect(jsonPath("$[0].runRate").value(18.0));
    }

    @Test
    void shouldReturnCompleteBallHistory() throws Exception {

        createDeliveries();

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(3))
                .andExpect(jsonPath("$.balls[0].type").value("ball"))
                .andExpect(jsonPath("$.balls[0].seq").value(1))
                .andExpect(jsonPath("$.balls[1].seq").value(2))
                .andExpect(jsonPath("$.balls[2].seq").value(3));
    }

    @Test
    void shouldReturnOnlyMissedDeliveries() throws Exception {

        createDeliveries();

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(2))
                .andExpect(jsonPath("$.balls[0].seq").value(2))
                .andExpect(jsonPath("$.balls[1].seq").value(3));
    }

    @Test
    void shouldReturnCorrectDeliveryDetails() throws Exception {

        createDeliveries();

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls[0].scoreAfter").value(1))
                .andExpect(jsonPath("$.balls[1].scoreAfter").value(5))
                .andExpect(jsonPath("$.balls[2].scoreAfter").value(6))
                .andExpect(jsonPath("$.balls[2].extraType").value("WIDE"))
                .andExpect(jsonPath("$.balls[2].extraRuns").value(1))
                .andExpect(jsonPath("$.balls[2].isLegal").value(false))
                .andExpect(jsonPath("$.balls[2].legalBallsAfter").value(2));
    }

    @Test
    void shouldReturnEmptyHistoryWhenCaughtUp() throws Exception {

        createDeliveries();

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls").isEmpty());
    }

    @Test
    void shouldReturnEmptyHistoryForFutureSequence() throws Exception {

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls").isEmpty());
    }

    @Test
    void shouldRejectNegativeSequence() throws Exception {

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidSequenceFormat() throws Exception {

        mockMvc.perform(get("/api/matches/demo/balls")
                        .param("since", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundForUnknownMatch() throws Exception {

        mockMvc.perform(get("/api/matches/unknown/balls"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectUnauthenticatedSimulation() throws Exception {

        mockMvc.perform(post("/api/matches/demo/simulate"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.error")
                        .value("Unauthorized"));
    }
}