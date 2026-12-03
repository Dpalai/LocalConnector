package com.localconnector.localconnector.auth.service;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import com.localconnector.localconnector.auth.entity.RefreshToken;
import com.localconnector.localconnector.auth.repository.RefreshTokenRepository;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthSessionService authSessionService;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            AuthSessionService authSessionService) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.authSessionService = authSessionService;
    }

    public String generateRawToken() {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hashBytes);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", exception);
        }
    }

    @Transactional
    public String createAndStoreToken(UUID sessionId, Instant expiresAt) {
        String rawToken = generateRawToken();

        String tokenHash = hashToken(rawToken);

        RefreshToken refreshToken = RefreshToken.create(
                sessionId,
                tokenHash,
                expiresAt
        );

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional(readOnly = true)
    public Optional<RefreshToken> findValidToken(String rawToken) {
        String tokenHash = hashToken(rawToken);

        return refreshTokenRepository.findByTokenHash(tokenHash)
                .filter(token -> token.getRevokedAt() == null)
                .filter(token -> token.getExpiresAt().isAfter(Instant.now()));
    }

    @Transactional
    public String rotateToken(String rawToken, Instant newExpiry) {

        RefreshToken oldToken = refreshTokenRepository
                .findByTokenHash(hashToken(rawToken))
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid refresh token"));

        // Detect reuse of an already-rotated token
        if (oldToken.getRevokedAt() != null) {
            if (oldToken.getReplacedByTokenId() != null) {
                authSessionService.revokeSessionForTokenReuse(
                        oldToken.getSessionId()
                );
            }

            throw new IllegalArgumentException("Invalid refresh token");
        }

        // Reject expired tokens
        if (!oldToken.getExpiresAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("Invalid refresh token");
        }

        // Generate replacement token
        String newRawToken = generateRawToken();
        String newTokenHash = hashToken(newRawToken);

        RefreshToken newToken = RefreshToken.create(
                oldToken.getSessionId(),
                newTokenHash,
                newExpiry
        );

        // Revoke old token before inserting replacement
        oldToken.revoke();
        refreshTokenRepository.saveAndFlush(oldToken);

        RefreshToken savedNewToken =
                refreshTokenRepository.save(newToken);

        oldToken.markReplacedBy(savedNewToken.getId());
        refreshTokenRepository.save(oldToken);

        return newRawToken;
    }
}
