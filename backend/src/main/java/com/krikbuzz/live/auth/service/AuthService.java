package com.krikbuzz.live.auth.service;

import com.krikbuzz.live.auth.dto.AuthResponse;
import com.krikbuzz.live.auth.dto.LoginRequest;
import com.krikbuzz.live.auth.dto.SignupRequest;
import com.krikbuzz.live.auth.dto.UserResponse;
import com.krikbuzz.live.auth.entity.User;
import com.krikbuzz.live.auth.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyPasswordHash;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyPasswordHash = passwordEncoder.encode(
                UUID.randomUUID().toString()
        );
    }

    @Transactional
    public AuthResponse signup(SignupRequest request) {

        String email = normalizeEmail(request.email());

        validatePasswordLength(request.password());

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        String passwordHash = passwordEncoder.encode(
                request.password()
        );

        User user = new User(
                request.name(),
                email,
                passwordHash
        );

        try {
            user = userRepository.saveAndFlush(user);

        } catch (DataIntegrityViolationException exception) {

            if (isUniqueViolation(exception)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Email is already registered"
                );
            }

            throw exception;
        }

        return createAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {

        String email = normalizeEmail(request.email());

        validatePasswordLength(request.password());

        Optional<User> optionalUser =
                userRepository.findByEmail(email);

        String passwordHash = optionalUser
                .map(User::getPasswordHash)
                .orElse(dummyPasswordHash);

        boolean passwordMatches = passwordEncoder.matches(
                request.password(),
                passwordHash
        );

        if (optionalUser.isEmpty() || !passwordMatches) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        return createAuthResponse(optionalUser.get());
    }

    private AuthResponse createAuthResponse(User user) {

        String token = jwtService.generateToken(user);

        return new AuthResponse(
                token,
                UserResponse.from(user)
        );
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private void validatePasswordLength(String password) {

        int passwordBytes = password
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (passwordBytes > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }
    }

    private boolean isUniqueViolation(Throwable exception) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof java.sql.SQLException sqlException
                    && "23505".equals(sqlException.getSQLState())) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }
}