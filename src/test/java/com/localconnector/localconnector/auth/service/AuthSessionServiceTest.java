package com.localconnector.localconnector.auth.service;

import com.localconnector.localconnector.auth.entity.AuthSession;
import com.localconnector.localconnector.auth.repository.AuthSessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class AuthSessionServiceTest {

    @Mock
    private AuthSessionRepository authSessionRepository;

    @InjectMocks
    private AuthSessionService authSessionService;

    @Test
    void createSessionShouldSaveNewSession() {
        UUID userId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(3600);

        when(authSessionRepository.save(any(AuthSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthSession result = authSessionService.createSession(userId, expiresAt);

        assertEquals(userId, result.getUserId());
        assertEquals(expiresAt, result.getExpiresAt());

        verify(authSessionRepository).save(any(AuthSession.class));
    }

    @Test
    void isSessionActiveShouldReturnTrueForValidSession() {
        UUID sessionId = UUID.randomUUID();

        when(authSessionRepository
                .findByIdAndRevokedAtIsNullAndExpiresAtAfter(
                        eq(sessionId),
                        any(Instant.class)
                ))
                .thenReturn(Optional.of(mock(AuthSession.class)));

        boolean result = authSessionService.isSessionActive(sessionId);

        assertTrue(result);
    }

    @Test
    void isSessionActiveShouldReturnFalseForInactiveSession() {
        UUID sessionId = UUID.randomUUID();

        when(authSessionRepository
                .findByIdAndRevokedAtIsNullAndExpiresAtAfter(
                        eq(sessionId),
                        any(Instant.class)
                ))
                .thenReturn(Optional.empty());

        boolean result = authSessionService.isSessionActive(sessionId);

        assertFalse(result);
    }

    @Test
    void revokeSessionShouldRevokeExistingSession() {
        UUID sessionId = UUID.randomUUID();

        AuthSession session = mock(AuthSession.class);

        when(authSessionRepository.findById(sessionId))
                .thenReturn(Optional.of(session));

        authSessionService.revokeSession(sessionId);

        verify(session).revoke();
    }

    @Test
    void updateSessionActivityShouldUpdateValidSession() {
        UUID sessionId = UUID.randomUUID();

        AuthSession session = mock(AuthSession.class);

        when(authSessionRepository
                .findByIdAndRevokedAtIsNullAndExpiresAtAfter(
                        eq(sessionId),
                        any(Instant.class)
                ))
                .thenReturn(Optional.of(session));

        authSessionService.updateSessionActivity(sessionId);

        verify(session).updateLastUsedAt();
    }
}