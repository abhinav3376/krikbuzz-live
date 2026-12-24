
package com.krikbuzz.live.commentary.controller;

import com.krikbuzz.live.commentary.dto.CommentaryResponse;
import com.krikbuzz.live.commentary.dto.CommentarySource;
import com.krikbuzz.live.commentary.repository.CommentaryRepository;
import com.krikbuzz.live.commentary.service.CommentaryRecoveryService;
import com.krikbuzz.live.commentary.service.CommentaryService;
import com.krikbuzz.live.match.entity.ExtraType;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import com.krikbuzz.live.match.service.BallProcessingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CommentaryIntegrationTest {

    private static final String MATCH_ID = "demo";

    private static final String MODEL =
            "gemini-3.5-flash-lite";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BallProcessingService ballProcessingService;

    @Autowired
    private CommentaryRepository commentaryRepository;

    @Autowired
    private CommentaryService commentaryService;

    @Autowired
    private CommentaryRecoveryService recoveryService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldPersistFallbackCommentary() {

        long seq = createDelivery(4);

        CommentaryResponse response =
                commentaryRepository.saveFallback(
                        MATCH_ID,
                        seq,
                        "Four runs scored."
                ).orElseThrow();

        assertEquals(MATCH_ID, response.matchId());
        assertEquals(seq, response.seq());
        assertEquals("commentary", response.type());
        assertEquals("Four runs scored.", response.commentary());
        assertEquals(CommentarySource.FALLBACK, response.source());
        assertNull(response.model());
        assertNotNull(response.createdAt());
        assertNotNull(response.updatedAt());
    }

    @Test
    void shouldRetrieveStoredCommentary() {

        long seq = createDelivery(1);

        commentaryRepository.saveFallback(
                MATCH_ID,
                seq,
                "A single is scored."
        );

        CommentaryResponse response =
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).orElseThrow();

        assertEquals("A single is scored.", response.commentary());
        assertEquals(CommentarySource.FALLBACK, response.source());
    }

    @Test
    void shouldPreventDuplicateFallback() {

        long seq = createDelivery(4);

        assertTrue(
                commentaryRepository.saveFallback(
                        MATCH_ID,
                        seq,
                        "Original commentary."
                ).isPresent()
        );

        assertTrue(
                commentaryRepository.saveFallback(
                        MATCH_ID,
                        seq,
                        "Duplicate commentary."
                ).isEmpty()
        );

        CommentaryResponse response =
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).orElseThrow();

        assertEquals(
                "Original commentary.",
                response.commentary()
        );
    }

    @Test
    void shouldUpgradeFallbackToAi() {

        long seq = createDelivery(6);

        CommentaryResponse fallback =
                commentaryRepository.saveFallback(
                        MATCH_ID,
                        seq,
                        "Six runs scored."
                ).orElseThrow();

        CommentaryResponse upgraded =
                commentaryRepository.saveAiCommentary(
                        MATCH_ID,
                        seq,
                        "What a moment! Six runs scored.",
                        MODEL
                ).orElseThrow();

        assertEquals(CommentarySource.AI, upgraded.source());
        assertEquals(MODEL, upgraded.model());

        assertEquals(
                "What a moment! Six runs scored.",
                upgraded.commentary()
        );

        assertEquals(
                fallback.createdAt(),
                upgraded.createdAt()
        );

        assertFalse(
                upgraded.updatedAt()
                        .isBefore(fallback.updatedAt())
        );
    }

    @Test
    void shouldPreventFallbackFromOverwritingAi() {

        long seq = createDelivery(6);

        commentaryRepository.saveAiCommentary(
                MATCH_ID,
                seq,
                "AI commentary.",
                MODEL
        );

        assertTrue(
                commentaryRepository.saveFallback(
                        MATCH_ID,
                        seq,
                        "Fallback commentary."
                ).isEmpty()
        );

        CommentaryResponse response =
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).orElseThrow();

        assertEquals(CommentarySource.AI, response.source());
        assertEquals("AI commentary.", response.commentary());
    }

    @Test
    void shouldPreventRepeatedAiUpgrade() {

        long seq = createDelivery(6);

        commentaryRepository.saveAiCommentary(
                MATCH_ID,
                seq,
                "First AI commentary.",
                MODEL
        );

        assertTrue(
                commentaryRepository.saveAiCommentary(
                        MATCH_ID,
                        seq,
                        "Second AI commentary.",
                        MODEL
                ).isEmpty()
        );

        CommentaryResponse response =
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).orElseThrow();

        assertEquals(
                "First AI commentary.",
                response.commentary()
        );
    }

    @Test
    void shouldReturnRecentCommentaryInSequenceOrder() {

        long first = createDelivery(1);
        long second = createDelivery(4);
        long third = createDelivery(6);

        commentaryRepository.saveFallback(
                MATCH_ID,
                third,
                "Third delivery."
        );

        commentaryRepository.saveFallback(
                MATCH_ID,
                first,
                "First delivery."
        );

        commentaryRepository.saveFallback(
                MATCH_ID,
                second,
                "Second delivery."
        );

        List<CommentaryResponse> responses =
                commentaryRepository.findRecent(
                        MATCH_ID,
                        2
                );

        assertEquals(2, responses.size());
        assertEquals(second, responses.get(0).seq());
        assertEquals(third, responses.get(1).seq());
    }

    @Test
    void shouldRejectCommentaryForNonexistentBall() {

        assertThrows(
                DataIntegrityViolationException.class,
                () -> commentaryRepository.saveFallback(
                        MATCH_ID,
                        Long.MAX_VALUE,
                        "Invalid delivery."
                )
        );
    }

    @Test
    void shouldGenerateAndPersistActualFallback() {

        long seq = createDelivery(4);

        commentaryService.processBall(
                MATCH_ID,
                seq
        );

        CommentaryResponse response =
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).orElseThrow();

        assertEquals(
                CommentarySource.FALLBACK,
                response.source()
        );

        assertTrue(
                response.commentary().contains("Four runs")
        );

        assertTrue(
                response.commentary().contains("Score:")
        );

        assertNull(response.model());
    }

    @Test
    void shouldRecoverMissingHistoricalCommentary() {

        long seq = createDelivery(6);

        jdbcTemplate.update("""
                UPDATE balls
                SET created_at =
                    clock_timestamp() - INTERVAL '120 seconds'
                WHERE match_id = ?
                  AND seq = ?
                """,
                MATCH_ID,
                seq
        );

        assertTrue(
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).isEmpty()
        );

        recoveryService.recoverMissingCommentary();

        CommentaryResponse response =
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).orElseThrow();

        assertEquals(
                CommentarySource.FALLBACK,
                response.source()
        );

        assertTrue(
                response.commentary().contains("Six runs")
        );
    }

    @Test
    void shouldNotRecoverRecentDeliveryImmediately() {

        long seq = createDelivery(1);

        recoveryService.recoverMissingCommentary();

        assertTrue(
                commentaryRepository.findByMatchIdAndSeq(
                        MATCH_ID,
                        seq
                ).isEmpty()
        );
    }

    @Test
    void shouldAllowPublicCommentaryAccess() throws Exception {

        long seq = createDelivery(4);

        commentaryService.processBall(
                MATCH_ID,
                seq
        );

        mockMvc.perform(
                        get("/api/matches/demo/commentary")
                                .param("limit", "1")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value("demo"))
                .andExpect(jsonPath("$.commentary.length()").value(1))
                .andExpect(jsonPath("$.commentary[0].type")
                        .value("commentary"))
                .andExpect(jsonPath("$.commentary[0].seq")
                        .value((int) seq))
                .andExpect(jsonPath("$.commentary[0].source")
                        .value("FALLBACK"));
    }

    @Test
    void shouldReturnNotFoundForUnknownMatch() throws Exception {

        mockMvc.perform(
                        get("/api/matches/unknown/commentary")
                )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectZeroLimit() throws Exception {

        mockMvc.perform(
                        get("/api/matches/demo/commentary")
                                .param("limit", "0")
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectExcessiveLimit() throws Exception {

        mockMvc.perform(
                        get("/api/matches/demo/commentary")
                                .param("limit", "501")
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidLimitFormat() throws Exception {

        mockMvc.perform(
                        get("/api/matches/demo/commentary")
                                .param("limit", "abc")
                )
                .andExpect(status().isBadRequest());
    }

    private long createDelivery(int runs) {

        return ballProcessingService.processDelivery(
                MATCH_ID,
                new DeliveryOutcome(
                        runs,
                        0,
                        ExtraType.NONE,
                        false
                )
        ).getSeq();
    }
}
