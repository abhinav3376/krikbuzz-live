
package com.krikbuzz.live.chat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import com.krikbuzz.live.auth.service.JwtService;
import com.krikbuzz.live.chat.entity.ChatMessage;
import com.krikbuzz.live.chat.moderation.ModerationDecision;
import com.krikbuzz.live.chat.moderation.ModerationService;
import com.krikbuzz.live.chat.moderation.ModerationUnavailableException;
import com.krikbuzz.live.chat.repository.ChatMessageRepository;
import com.krikbuzz.live.match.entity.Match;
import com.krikbuzz.live.match.repository.MatchRepository;

import org.junit.jupiter.api.AfterEach;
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

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ChatIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private ModerationService moderationService;

    private String matchId;

    private String secondMatchId;

    private User user;

    private String token;

    @BeforeEach
    void setUp() {

        matchId = "chat-" + UUID.randomUUID();

        secondMatchId = "chat-" + UUID.randomUUID();

        Match match = new Match(
                matchId,
                "India",
                "Australia",
                20
        );

        match.start();

        matchRepository.saveAndFlush(match);

        Match secondMatch = new Match(
                secondMatchId,
                "England",
                "South Africa",
                20
        );

        secondMatch.start();

        matchRepository.saveAndFlush(secondMatch);

        user = userRepository.saveAndFlush(
                new User(
                        "Chat Integration Fan",
                        "chat-" + UUID.randomUUID()
                                + "@example.com",
                        passwordEncoder.encode(
                                "TestPassword@123"
                        )
                )
        );

        token = jwtService.generateToken(user);

        when(moderationService.moderate(anyString()))
                .thenReturn(ModerationDecision.allow());
    }

    @AfterEach
    void cleanUp() {

        jdbcTemplate.update(
                "DELETE FROM chat_messages WHERE match_id IN (?, ?)",
                matchId,
                secondMatchId
        );

        matchRepository.deleteById(matchId);

        matchRepository.deleteById(secondMatchId);

        if (user != null) {
            userRepository.deleteById(user.getId());
        }
    }

    private ResultActions sendMessage(String text)
            throws Exception {

        return mockMvc.perform(
                post("/api/matches/{matchId}/chat", matchId)
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                objectMapper.writeValueAsString(
                                        Map.of("text", text)
                                )
                        )
        );
    }

    private int countMessages() {

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM chat_messages
                WHERE match_id = ?
                """,
                Integer.class,
                matchId
        );

        return count == null ? 0 : count;
    }

    @Test
    void shouldAllowPublicChatHistory() throws Exception {

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/chat",
                                matchId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.messages").isEmpty());
    }

    @Test
    void shouldRejectUnauthenticatedSubmission()
            throws Exception {

        mockMvc.perform(
                        post(
                                "/api/matches/{matchId}/chat",
                                matchId
                        )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        "{\"text\":\"Great match!\"}"
                                )
                )
                .andExpect(status().isUnauthorized());

        assertEquals(0, countMessages());

        verifyNoInteractions(moderationService);
    }

    @Test
    void shouldPersistApprovedMessage() throws Exception {

        sendMessage("Great batting!")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("chat"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.matchId").value(matchId))
                .andExpect(jsonPath("$.userId").value(user.getId()))
                .andExpect(jsonPath("$.name").value(user.getName()))
                .andExpect(jsonPath("$.text").value("Great batting!"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        assertEquals(1, countMessages());

        verify(moderationService).moderate("Great batting!");
    }

    @Test
    void shouldRejectAbusiveMessage() throws Exception {

        when(moderationService.moderate("Abusive message"))
                .thenReturn(
                        ModerationDecision.reject(
                                "Message violates our community guidelines"
                        )
                );

        sendMessage("Abusive message")
                .andExpect(status().is(422));

        assertEquals(0, countMessages());
    }

    @Test
    void shouldFailClosedWhenModerationUnavailable()
            throws Exception {

        when(moderationService.moderate(anyString()))
                .thenThrow(
                        new ModerationUnavailableException()
                );

        sendMessage("Great match!")
                .andExpect(status().isServiceUnavailable());

        assertEquals(0, countMessages());
    }

    @Test
    void shouldRejectBlankMessage() throws Exception {

        sendMessage("   ")
                .andExpect(status().isBadRequest());

        assertEquals(0, countMessages());

        verifyNoInteractions(moderationService);
    }

    @Test
    void shouldRejectOversizedMessage() throws Exception {

        sendMessage("a".repeat(501))
                .andExpect(status().isBadRequest());

        assertEquals(0, countMessages());

        verifyNoInteractions(moderationService);
    }

    @Test
    void shouldTrimMessageBeforeModeration()
            throws Exception {

        sendMessage("   Great match!   ")
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.text").value("Great match!")
                );

        verify(moderationService).moderate("Great match!");

        assertEquals(1, countMessages());
    }

    @Test
    void shouldRejectUnknownMatch() throws Exception {

        mockMvc.perform(
                        post(
                                "/api/matches/{matchId}/chat",
                                "unknown-" + UUID.randomUUID()
                        )
                                .header(
                                        "Authorization",
                                        "Bearer " + token
                                )
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content(
                                        "{\"text\":\"Great match!\"}"
                                )
                )
                .andExpect(status().isNotFound());

        assertEquals(0, countMessages());

        verifyNoInteractions(moderationService);
    }

    @Test
    void shouldRejectUnknownMatchHistory()
            throws Exception {

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/chat",
                                "unknown-" + UUID.randomUUID()
                        )
                )
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnMessagesInChronologicalOrder()
            throws Exception {

        sendMessage("First message")
                .andExpect(status().isCreated());

        sendMessage("Second message")
                .andExpect(status().isCreated());

        sendMessage("Third message")
                .andExpect(status().isCreated());

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/chat",
                                matchId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.messages[0].text")
                        .value("First message"))
                .andExpect(jsonPath("$.messages[1].text")
                        .value("Second message"))
                .andExpect(jsonPath("$.messages[2].text")
                        .value("Third message"));
    }

    @Test
    void shouldIsolateChatBetweenMatches()
            throws Exception {

        sendMessage("India match message")
                .andExpect(status().isCreated());

        chatMessageRepository.saveAndFlush(
                new ChatMessage(
                        secondMatchId,
                        user.getId(),
                        "England match message"
                )
        );

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/chat",
                                matchId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].text")
                        .value("India match message"));

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/chat",
                                secondMatchId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].text")
                        .value("England match message"));
    }

    @Test
    void shouldReturnOnlyLatestFiftyMessages()
            throws Exception {

        for (int i = 1; i <= 55; i++) {

            chatMessageRepository.save(
                    new ChatMessage(
                            matchId,
                            user.getId(),
                            "Message " + i
                    )
            );
        }

        mockMvc.perform(
                        get(
                                "/api/matches/{matchId}/chat",
                                matchId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(50))
                .andExpect(jsonPath("$.messages[0].text")
                        .value("Message 6"))
                .andExpect(jsonPath("$.messages[49].text")
                        .value("Message 55"));
    }

    @Test
    void shouldEnforceRateLimitBeforeModeration()
            throws Exception {

        for (int i = 1; i <= 5; i++) {

            sendMessage("Message " + i)
                    .andExpect(status().isCreated());
        }

        sendMessage("Sixth message")
                .andExpect(status().isTooManyRequests());

        assertEquals(5, countMessages());

        verify(moderationService, times(5))
                .moderate(anyString());
    }

    @Test
    void shouldCountRejectedMessagesTowardsRateLimit()
            throws Exception {

        when(moderationService.moderate(anyString()))
                .thenReturn(
                        ModerationDecision.reject(
                                "Message violates our community guidelines"
                        )
                );

        for (int i = 1; i <= 5; i++) {

            sendMessage("Rejected message " + i)
                    .andExpect(status().is(422));
        }

        sendMessage("Sixth message")
                .andExpect(status().isTooManyRequests());

        assertEquals(0, countMessages());

        verify(moderationService, times(5))
                .moderate(anyString());
    }
}
