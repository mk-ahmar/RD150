package com.rd150.webapp.service;

import com.rd150.webapp.config.AuthProperties;
import com.rd150.webapp.dto.LoginRequest;
import com.rd150.webapp.dto.RegisterRequest;
import com.rd150.webapp.dto.UserResponse;
import com.rd150.webapp.model.UserAccount;
import com.rd150.webapp.model.UserSession;
import com.rd150.webapp.repository.UserAccountRepository;
import com.rd150.webapp.repository.UserSessionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final int TOKEN_BYTES = 32;

    private final UserAccountRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
        UserAccountRepository userRepository,
        UserSessionRepository sessionRepository,
        PasswordEncoder passwordEncoder,
        AuthProperties authProperties
    ) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.authProperties = authProperties;
    }

    public record AuthSessionResult(UserResponse user, String rawToken, Duration ttl) {
    }

    /**
     * Register a new user account with a BCrypt-hashed password and open an authenticated session.
     */
    @Transactional
    public AuthSessionResult register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateEmailException(
                "An account with this email already exists. Please log in instead."
            );
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        UserAccount created;
        try {
            created = userRepository.saveAndFlush(
                new UserAccount(
                    request.firstName(),
                    request.lastName(),
                    request.email(),
                    encodedPassword,
                    Instant.now()
                )
            );
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException(
                "An account with this email already exists. Please log in instead."
            );
        }

        return issueSession(created);
    }

    /**
     * Authenticate an existing user by email ID and password and issue a fresh session token.
     */
    @Transactional
    public AuthSessionResult login(LoginRequest request) {
        UserAccount user = userRepository
            .findByEmailIgnoreCase(request.email())
            .orElseThrow(() -> new InvalidCredentialsException("Invalid email ID or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email ID or password.");
        }

        return issueSession(user);
    }

    /**
     * Resolve an active non-expired session token back to its owning user entity.
     */
    @Transactional
    public Optional<UserAccount> findAuthenticatedAccount(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }

        String tokenHash = hashToken(rawToken);
        Optional<UserSession> found = sessionRepository.findById(tokenHash);
        if (found.isEmpty()) {
            return Optional.empty();
        }

        UserSession session = found.get();
        if (!session.getExpiresAt().isAfter(Instant.now())) {
            sessionRepository.deleteById(tokenHash);
            return Optional.empty();
        }

        return Optional.of(session.getUser());
    }

    /**
     * Resolve an active non-expired session token back to its public user summary.
     */
    @Transactional
    public Optional<UserResponse> findAuthenticatedUser(String rawToken) {
        return findAuthenticatedAccount(rawToken).map(UserResponse::from);
    }

    /**
     * Revoke an active session token if present.
     */
    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        sessionRepository.deleteById(hashToken(rawToken));
    }

    private AuthSessionResult issueSession(UserAccount user) {
        Instant now = Instant.now();
        sessionRepository.deleteExpired(now);

        byte[] tokenBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        Duration ttl = authProperties.getSessionTtl();
        Instant expiresAt = now.plus(ttl);
        sessionRepository.save(new UserSession(hashToken(rawToken), user, now, expiresAt));

        return new AuthSessionResult(UserResponse.from(user), rawToken, ttl);
    }

    private static String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
