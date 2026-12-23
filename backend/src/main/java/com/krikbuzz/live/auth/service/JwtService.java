package com.krikbuzz.live.auth.service;

import com.krikbuzz.live.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final JwtParser jwtParser;
    private final long expirationMs;
    private final String issuer;

    public JwtService(
            @Value("${krikbuzz.jwt.secret}") String secret,
            @Value("${krikbuzz.jwt.expiration-ms}") long expirationMs,
            @Value("${krikbuzz.jwt.issuer}") String issuer
    ) {
        byte[] keyBytes = Decoders.BASE64.decode(secret);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT secret must contain at least 256 bits"
            );
        }

        if (expirationMs <= 0) {
            throw new IllegalArgumentException(
                    "JWT expiration must be positive"
            );
        }

        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT issuer must not be empty"
            );
        }

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
        this.issuer = issuer;

        this.jwtParser = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .build();
    }

    public String generateToken(User user) {

        if (user.getId() == null) {
            throw new IllegalArgumentException(
                    "Cannot generate token for an unsaved user"
            );
        }

        Instant now = Instant.now();

        return Jwts.builder()
                .subject(user.getId().toString())
                .issuer(issuer)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Long extractUserId(String token) {

        Claims claims = parseClaims(token);

        long userId = Long.parseLong(claims.getSubject());

        if (userId <= 0) {
            throw new JwtException("Invalid user ID");
        }

        return userId;
    }

    public boolean isTokenValid(String token) {

        try {
            extractUserId(token);
            return true;

        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    private Claims parseClaims(String token) {

        Jws<Claims> signedClaims = jwtParser.parseSignedClaims(token);

        if (!"HS256".equals(signedClaims.getHeader().getAlgorithm())) {
            throw new JwtException("Unsupported signing algorithm");
        }

        Claims claims = signedClaims.getPayload();

        if (claims.getExpiration() == null) {
            throw new JwtException("Token expiration is required");
        }

        if (claims.getSubject() == null) {
            throw new JwtException("Token subject is required");
        }

        return claims;
    }
}