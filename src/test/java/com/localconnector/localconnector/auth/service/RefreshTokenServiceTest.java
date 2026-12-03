package com.localconnector.localconnector.auth.service;

import com.localconnector.localconnector.auth.entity.RefreshToken;
import com.localconnector.localconnector.auth.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.localconnector.localconnector.auth.service.AuthSessionService;

class RefreshTokenServiceTest {

    private final RefreshTokenRepository repository =
            mock(RefreshTokenRepository.class);

    private final AuthSessionService authSessionService =
            mock(AuthSessionService.class);

    private final RefreshTokenService refreshTokenService =
            new RefreshTokenService(repository, authSessionService);
    @Test
    void generateRawTokenShouldReturnUniqueTokens() {
        String firstToken = refreshTokenService.generateRawToken();
        String secondToken = refreshTokenService.generateRawToken();

        assertNotNull(firstToken);
        assertNotNull(secondToken);
        assertNotEquals(firstToken, secondToken);
    }

    @Test
    void hashTokenShouldReturnConsistentHash() {
        String rawToken = "test-refresh-token";

        String firstHash = refreshTokenService.hashToken(rawToken);
        String secondHash = refreshTokenService.hashToken(rawToken);

        assertEquals(firstHash, secondHash);
        assertEquals(64, firstHash.length());
    }

    @Test
    void findValidTokenShouldReturnTokenWhenValid() {
        String rawToken = "test-refresh-token";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        RefreshToken token = RefreshToken.create(
                UUID.randomUUID(),
                tokenHash,
                Instant.now().plusSeconds(3600)
        );

        when(repository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(token));

        Optional<RefreshToken> result =
                refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isPresent());
        assertEquals(tokenHash, result.get().getTokenHash());
    }

    @Test
    void findValidTokenShouldReturnEmptyWhenTokenDoesNotExist() {
        String rawToken = "unknown-token";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        when(repository.findByTokenHash(tokenHash))
                .thenReturn(Optional.empty());

        Optional<RefreshToken> result =
                refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void findValidTokenShouldReturnEmptyWhenTokenIsRevoked() {
        String rawToken = "revoked-refresh-token";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        RefreshToken token = RefreshToken.create(
                UUID.randomUUID(),
                tokenHash,
                Instant.now().plusSeconds(3600)
        );

        token.revoke();

        when(repository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(token));

        Optional<RefreshToken> result =
                refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void findValidTokenShouldReturnEmptyWhenTokenIsExpired() {
        String rawToken = "expired-refresh-token";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        RefreshToken token = RefreshToken.create(
                UUID.randomUUID(),
                tokenHash,
                Instant.now().minusSeconds(3600)
        );

        when(repository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(token));

        Optional<RefreshToken> result =
                refreshTokenService.findValidToken(rawToken);

        assertTrue(result.isEmpty());
    }

    @Test
    void rotateTokenShouldCreateReplacementToken() {
        UUID sessionId = UUID.randomUUID();

        String rawToken = "old-refresh-token";
        String oldHash = refreshTokenService.hashToken(rawToken);

        RefreshToken oldToken = RefreshToken.create(
                sessionId,
                oldHash,
                Instant.now().plusSeconds(3600)
        );

        when(repository.findByTokenHash(oldHash))
                .thenReturn(Optional.of(oldToken));

        when(repository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> {
                    RefreshToken token = invocation.getArgument(0);

                    try {
                        var field = RefreshToken.class.getDeclaredField("id");
                        field.setAccessible(true);
                        field.set(token, UUID.randomUUID());
                    } catch (Exception exception) {
                        throw new RuntimeException(exception);
                    }

                    return token;
                });

        String newRawToken = refreshTokenService.rotateToken(
                rawToken,
                Instant.now().plusSeconds(7200)
        );

        assertNotNull(newRawToken);
        assertNotEquals(rawToken, newRawToken);
        assertNotNull(oldToken.getRevokedAt());
        assertNotNull(oldToken.getReplacedByTokenId());
    }

    @Test
    void rotateTokenShouldRevokeSessionWhenOldRotatedTokenIsReused() {
        UUID sessionId = UUID.randomUUID();

        String rawToken = "reused-refresh-token";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        RefreshToken oldToken = RefreshToken.create(
                sessionId,
                tokenHash,
                Instant.now().plusSeconds(3600)
        );

        oldToken.revoke();
        oldToken.markReplacedBy(UUID.randomUUID());

        when(repository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(oldToken));

        assertThrows(
                IllegalArgumentException.class,
                () -> refreshTokenService.rotateToken(
                        rawToken,
                        Instant.now().plusSeconds(7200)
                )
        );

        verify(authSessionService)
                .revokeSessionForTokenReuse(sessionId);
    }
    @Test
    void rotateTokenShouldLookUpTokenInsideTransaction() {
        String rawToken = "locking-test-token";
        String tokenHash = refreshTokenService.hashToken(rawToken);

        RefreshToken token = RefreshToken.create(
                UUID.randomUUID(),
                tokenHash,
                Instant.now().plusSeconds(3600)
        );

        when(repository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(token));

        when(repository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> {
                    RefreshToken saved = invocation.getArgument(0);

                    try {
                        var field = RefreshToken.class.getDeclaredField("id");
                        field.setAccessible(true);
                        if (field.get(saved) == null) {
                            field.set(saved, UUID.randomUUID());
                        }
                    } catch (Exception exception) {
                        throw new RuntimeException(exception);
                    }

                    return saved;
                });

        assertDoesNotThrow(() ->
                refreshTokenService.rotateToken(
                        rawToken,
                        Instant.now().plusSeconds(7200)
                )
        );

        verify(repository).findByTokenHash(tokenHash);
    }
}