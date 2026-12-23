package com.krikbuzz.live.match.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import com.krikbuzz.live.auth.service.JwtService;
import com.krikbuzz.live.match.entity.*;
import com.krikbuzz.live.match.repository.*;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SimulationSecurityIntegrationTest {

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
    private BallRepository ballRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${krikbuzz.jwt.secret}")
    private String jwtSecret;

    @Value("${krikbuzz.jwt.issuer}")
    private String jwtIssuer;

    private String matchId;
    private String fanEmail;
    private String adminEmail;

    private Long fanId;
    private Long adminId;

    private String fanToken;
    private String adminToken;

    @BeforeEach
    void setUp() {

        String uniqueId = UUID.randomUUID().toString();

        matchId = "security-" + uniqueId;
        fanEmail = "fan-" + uniqueId + "@example.com";
        adminEmail = "admin-" + uniqueId + "@example.com";

        transactionTemplate.executeWithoutResult(status -> {

            Match match = new Match(
                    matchId, "India", "Australia", 20
            );

            match.start();

            matchRepository.saveAndFlush(match);

            List<Player> players = new ArrayList<>();

            for (char side : new char[]{'A', 'B'}) {

                for (int i = 0; i < 11; i++) {

                    PlayerRole role = i < 6
                            ? PlayerRole.BATTER
                            : PlayerRole.BOWLER;

                    players.add(new Player(
                            matchId,
                            "Player-" + side + "-" + i,
                            side,
                            role
                    ));
                }
            }

            playerRepository.saveAllAndFlush(players);

            MatchCycle cycle =
                    matchCycleRepository.saveAndFlush(
                            new MatchCycle(matchId, 1)
                    );

            Innings first =
                    new Innings(cycle.getId(), 1, 'A');

            first.start();

            inningsRepository.saveAndFlush(first);

            inningsRepository.saveAndFlush(
                    new Innings(cycle.getId(), 2, 'B')
            );

            overRepository.saveAndFlush(
                    new Over(first.getId(), 1)
            );
        });

        String passwordHash =
                passwordEncoder.encode("SecurityTest@123");

        User fan = userRepository.saveAndFlush(
                new User(
                        "Security Test Fan",
                        fanEmail,
                        passwordHash
                )
        );

        User admin = userRepository.saveAndFlush(
                new User(
                        "Security Test Admin",
                        adminEmail,
                        passwordHash
                )
        );

        fanId = fan.getId();
        adminId = admin.getId();

        updateRole(adminId, "ADMIN");

        fanToken = jwtService.generateToken(
                userRepository.findById(fanId).orElseThrow()
        );

        adminToken = jwtService.generateToken(
                userRepository.findById(adminId).orElseThrow()
        );
    }

    @AfterEach
    void cleanUp() {

        transactionTemplate.executeWithoutResult(status -> {

            jdbcTemplate.update("""
                    DELETE FROM balls
                    WHERE match_id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM overs
                    WHERE innings_id IN (
                        SELECT i.id
                        FROM innings i
                        JOIN match_cycles c
                        ON i.cycle_id = c.id
                        WHERE c.match_id = ?
                    )
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM innings
                    WHERE cycle_id IN (
                        SELECT id FROM match_cycles
                        WHERE match_id = ?
                    )
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM match_cycles
                    WHERE match_id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM players
                    WHERE match_id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM matches
                    WHERE id = ?
                    """, matchId);

            jdbcTemplate.update("""
                    DELETE FROM users
                    WHERE email IN (?, ?)
                    """, fanEmail, adminEmail);
        });
    }

    private void updateRole(Long userId, String role) {

        int updated = jdbcTemplate.update("""
                UPDATE users
                SET role = ?
                WHERE id = ?
                """, role, userId);

        assertEquals(1, updated);
    }

    private ResultActions simulate(String token)
            throws Exception {

        return mockMvc.perform(
                post("/api/matches/{matchId}/simulate", matchId)
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        );
    }

    private long getStoredBallCount() {

        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM balls
                WHERE match_id = ?
                """, Long.class, matchId);

        return count == null ? 0 : count;
    }

    private void assertMatchUnchanged() {

        Match match = matchRepository.findById(matchId)
                .orElseThrow();

        assertEquals(0L, match.getLastSeq());

        assertEquals(0L, getStoredBallCount());

        MatchCycle cycle = matchCycleRepository
                .findByMatchIdAndStatus(
                        matchId, CycleStatus.LIVE
                )
                .orElseThrow();

        Innings innings = inningsRepository
                .findByCycleIdAndStatus(
                        cycle.getId(), InningsStatus.LIVE
                )
                .orElseThrow();

        assertEquals(0, innings.getRuns());
        assertEquals(0, innings.getWickets());
        assertEquals(0, innings.getLegalBalls());

        Over over = overRepository
                .findByInningsIdAndOverNumber(
                        innings.getId(), 1
                )
                .orElseThrow();

        assertEquals(OverStatus.OPEN, over.getStatus());
    }

    @Test
    void shouldRejectAnonymousSimulation() throws Exception {

        mockMvc.perform(
                        post("/api/matches/{matchId}/simulate", matchId)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "WWW-Authenticate", "Bearer"
                ));

        assertMatchUnchanged();
    }

    @Test
    void shouldRejectInvalidJwt() throws Exception {

        simulate("invalid-token")
                .andExpect(status().isUnauthorized());

        assertMatchUnchanged();
    }

    @Test
    void shouldRejectExpiredJwt() throws Exception {

        Instant now = Instant.now();

        String expiredToken = Jwts.builder()
                .subject(adminId.toString())
                .issuer(jwtIssuer)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(
                        Keys.hmacShaKeyFor(
                                Decoders.BASE64.decode(jwtSecret)
                        ),
                        Jwts.SIG.HS256
                )
                .compact();

        simulate(expiredToken)
                .andExpect(status().isUnauthorized());

        assertMatchUnchanged();
    }

    @Test
    void shouldRejectFanSimulation() throws Exception {

        simulate(fanToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"));

        assertMatchUnchanged();
    }

    @Test
    void shouldAllowAdminSimulation() throws Exception {

        simulate(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.seq").value(1))
                .andExpect(jsonPath("$.totalRuns").isNumber())
                .andExpect(jsonPath("$.isLegal").isBoolean())
                .andExpect(jsonPath("$.isWicket").isBoolean());

        assertEquals(1L, getStoredBallCount());
    }

    @Test
    void shouldPersistAdminGeneratedDelivery()
            throws Exception {

        String response = simulate(adminToken)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var json = objectMapper.readTree(response);

        Ball ball = ballRepository
                .findFirstByMatchIdOrderBySeqDesc(matchId)
                .orElseThrow();

        assertEquals(
                json.get("seq").asLong(),
                ball.getSeq()
        );

        assertEquals(
                json.get("totalRuns").asInt(),
                ball.getTotalRuns()
        );

        assertEquals(
                json.get("scoreAfter").asInt(),
                ball.getScoreAfter()
        );

        assertEquals(
                json.get("wicketsAfter").asInt(),
                ball.getWicketsAfter()
        );

        assertEquals(
                json.get("legalBallsAfter").asInt(),
                ball.getLegalBallsAfter()
        );

        assertEquals(
                json.get("isLegal").asBoolean(),
                ball.isLegal()
        );

        assertEquals(
                json.get("isWicket").asBoolean(),
                ball.isWicket()
        );

        assertEquals(1L, getStoredBallCount());
    }

    @Test
    void shouldRejectSimulationForUnknownMatch()
            throws Exception {

        mockMvc.perform(
                        post(
                                "/api/matches/{matchId}/simulate",
                                "missing-" + UUID.randomUUID()
                        )
                                .header(
                                        "Authorization",
                                        "Bearer " + adminToken
                                )
                )
                .andExpect(status().isNotFound());

        assertMatchUnchanged();
    }

    @Test
    void shouldAllowPromotedFanUsingExistingToken()
            throws Exception {

        simulate(fanToken)
                .andExpect(status().isForbidden());

        assertMatchUnchanged();

        updateRole(fanId, "ADMIN");

        simulate(fanToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seq").value(1));

        assertEquals(1L, getStoredBallCount());
    }

    @Test
    void shouldRejectDemotedAdminUsingExistingToken()
            throws Exception {

        updateRole(adminId, "FAN");

        simulate(adminToken)
                .andExpect(status().isForbidden());

        assertMatchUnchanged();
    }

    @Test
    void shouldGenerateSequentialAdminDeliveries()
            throws Exception {

        simulate(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seq").value(1));

        simulate(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seq").value(2));

        simulate(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seq").value(3));

        assertEquals(3L, getStoredBallCount());

        Match match = matchRepository.findById(matchId)
                .orElseThrow();

        assertEquals(3L, match.getLastSeq());
    }
}