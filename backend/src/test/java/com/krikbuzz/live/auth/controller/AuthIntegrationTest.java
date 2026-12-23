package com.krikbuzz.live.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.auth.entity.Role;
import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import com.krikbuzz.live.auth.service.JwtService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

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

    private String email;

    private static final String PASSWORD = "TestPassword@123";

    @BeforeEach
    void setUp() {

        email = "auth-test-" + UUID.randomUUID()
                + "@example.com";
    }

    @AfterEach
    void cleanUp() {

        userRepository.findByEmail(email)
                .ifPresent(userRepository::delete);
    }

    private ResultActions signup(Map<String, ?> body)
            throws Exception {

        return mockMvc.perform(
                post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
        );
    }

    private ResultActions login(String email, String password)
            throws Exception {

        return mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of(
                                        "email", email,
                                        "password", password
                                )
                        ))
        );
    }

    private String registerUser() throws Exception {

        String response = signup(Map.of(
                "name", "Test Fan",
                "email", email,
                "password", PASSWORD
        ))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response)
                .get("token")
                .asText();
    }

    @Test
    void shouldRegisterNewFan() throws Exception {

        signup(Map.of(
                "name", "Test Fan",
                "email", email,
                "password", PASSWORD
        ))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.id").isNumber())
                .andExpect(jsonPath("$.user.name").value("Test Fan"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        assertTrue(userRepository.existsByEmail(email));
    }

    @Test
    void shouldStoreBCryptPasswordHash() throws Exception {

        registerUser();

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        String hash = user.getPasswordHash();

        assertNotEquals(PASSWORD, hash);
        assertTrue(passwordEncoder.matches(PASSWORD, hash));
        assertEquals(60, hash.length());
        assertTrue(hash.startsWith("$2a$12$"));
    }

    @Test
    void shouldGenerateDifferentHashesForSamePassword() {

        String first = passwordEncoder.encode(PASSWORD);
        String second = passwordEncoder.encode(PASSWORD);

        assertNotEquals(first, second);

        assertTrue(passwordEncoder.matches(PASSWORD, first));
        assertTrue(passwordEncoder.matches(PASSWORD, second));
    }

    @Test
    void shouldRejectDuplicateEmail() throws Exception {

        registerUser();

        signup(Map.of(
                "name", "Duplicate Fan",
                "email", email,
                "password", PASSWORD
        ))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldNormalizeEmail() throws Exception {

        signup(Map.of(
                "name", "Test Fan",
                "email", email.toUpperCase(java.util.Locale.ROOT),
                "password", PASSWORD
        ))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email));

        assertTrue(userRepository.existsByEmail(email));
    }

    @Test
    void shouldRejectCaseInsensitiveDuplicateEmail()
            throws Exception {

        registerUser();

        signup(Map.of(
                "name", "Duplicate Fan",
                "email", email.toUpperCase(java.util.Locale.ROOT),
                "password", PASSWORD
        ))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldPreventAdminSelfRegistration()
            throws Exception {

        signup(Map.of(
                "name", "Fake Admin",
                "email", email,
                "password", PASSWORD,
                "role", "ADMIN"
        ))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("FAN"));

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        assertEquals(Role.FAN, user.getRole());
    }

    @Test
    void shouldRejectInvalidEmail() throws Exception {

        signup(Map.of(
                "name", "Test Fan",
                "email", "invalid-email",
                "password", PASSWORD
        ))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectBlankName() throws Exception {

        signup(Map.of(
                "name", " ",
                "email", email,
                "password", PASSWORD
        ))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectShortPassword() throws Exception {

        signup(Map.of(
                "name", "Test Fan",
                "email", email,
                "password", "123"
        ))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectPasswordExceedingBCryptByteLimit()
            throws Exception {

        signup(Map.of(
                "name", "Test Fan",
                "email", email,
                "password", "é".repeat(40)
        ))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectMissingPassword() throws Exception {

        signup(Map.of(
                "name", "Test Fan",
                "email", email
        ))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldLoginWithCorrectCredentials()
            throws Exception {

        registerUser();

        login(email, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void shouldRejectIncorrectPassword() throws Exception {

        registerUser();

        login(email, "IncorrectPassword@123")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectUnknownEmail() throws Exception {

        login(email, PASSWORD)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldLoginWithCaseInsensitiveEmail()
            throws Exception {

        registerUser();

        login(
                email.toUpperCase(java.util.Locale.ROOT),
                PASSWORD
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(email));
    }

    @Test
    void shouldReturnValidJwtForRegisteredUser()
            throws Exception {

        String token = registerUser();

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        assertTrue(jwtService.isTokenValid(token));

        assertEquals(
                user.getId(),
                jwtService.extractUserId(token)
        );
    }

    @Test
    void shouldAcceptValidBearerToken() throws Exception {

        String token = registerUser();

        mockMvc.perform(
                        get("/api/matches")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isOk());
    }

    @Test
    void shouldRejectInvalidBearerToken() throws Exception {

        mockMvc.perform(
                        get("/api/matches")
                                .header(
                                        "Authorization",
                                        "Bearer invalid-token"
                                )
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectTokenForDeletedUser() throws Exception {

        String token = registerUser();

        User user = userRepository.findByEmail(email)
                .orElseThrow();

        userRepository.delete(user);

        mockMvc.perform(
                        get("/api/matches")
                                .header("Authorization", "Bearer " + token)
                )
                .andExpect(status().isUnauthorized());
    }
}