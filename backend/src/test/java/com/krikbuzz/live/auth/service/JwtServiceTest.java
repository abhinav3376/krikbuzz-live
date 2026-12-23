package com.krikbuzz.live.auth.service;

import com.krikbuzz.live.auth.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET =
            Base64.getEncoder().encodeToString(new byte[32]);

    private static final String ISSUER = "krikbuzz-live-test";

    private JwtService jwtService;
    private User user;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {

        jwtService = new JwtService(
                SECRET,
                3600000,
                ISSUER
        );

        signingKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode(SECRET)
        );

        user = new User(
                "Test Fan",
                "fan@example.com",
                "unused-test-hash"
        );

        ReflectionTestUtils.setField(user, "id", 42L);
    }

    @Test
    void shouldGenerateValidToken() {

        String token = jwtService.generateToken(user);

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void shouldExtractCorrectUserId() {

        String token = jwtService.generateToken(user);

        assertEquals(
                42L,
                jwtService.extractUserId(token)
        );
    }

    @Test
    void shouldRejectExpiredToken() {

        Instant now = Instant.now();

        String token = Jwts.builder()
                .subject("42")
                .issuer(ISSUER)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectMalformedToken() {

        assertFalse(
                jwtService.isTokenValid("invalid-token")
        );
    }

    @Test
    void shouldRejectTamperedToken() {

        String token = jwtService.generateToken(user);

        String[] parts = token.split("\\.");

        char first = parts[2].charAt(0);

        char replacement = first == 'A' ? 'B' : 'A';

        parts[2] = replacement + parts[2].substring(1);

        String tamperedToken = String.join(".", parts);

        assertFalse(
                jwtService.isTokenValid(tamperedToken)
        );
    }

    @Test
    void shouldRejectTokenSignedWithDifferentKey() {

        byte[] differentKey = new byte[32];

        differentKey[0] = 1;

        JwtService otherService = new JwtService(
                Base64.getEncoder().encodeToString(differentKey),
                3600000,
                ISSUER
        );

        String token = otherService.generateToken(user);

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectIncorrectIssuer() {

        JwtService otherService = new JwtService(
                SECRET,
                3600000,
                "incorrect-issuer"
        );

        String token = otherService.generateToken(user);

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectTokenWithoutExpiration() {

        String token = Jwts.builder()
                .subject("42")
                .issuer(ISSUER)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectTokenWithoutSubject() {

        String token = Jwts.builder()
                .issuer(ISSUER)
                .expiration(
                        Date.from(Instant.now().plusSeconds(60))
                )
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectInvalidUserId() {

        String token = Jwts.builder()
                .subject("0")
                .issuer(ISSUER)
                .expiration(
                        Date.from(Instant.now().plusSeconds(60))
                )
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtService.isTokenValid(token));
    }

    @Test
    void shouldRejectUnsavedUser() {

        User unsavedUser = new User(
                "New Fan",
                "new@example.com",
                "unused-test-hash"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> jwtService.generateToken(unsavedUser)
        );
    }

    @Test
    void shouldRejectWeakSigningKey() {

        String weakSecret = Base64.getEncoder()
                .encodeToString(new byte[16]);

        assertThrows(
                IllegalArgumentException.class,
                () -> new JwtService(
                        weakSecret,
                        3600000,
                        ISSUER
                )
        );
    }
}