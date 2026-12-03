package com.localconnector.localconnector.auth.service;

import com.localconnector.localconnector.auth.entity.AuthSession;
import com.localconnector.localconnector.auth.repository.AuthSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthSessionService {

    private final AuthSessionRepository authSessionRepository;

    public AuthSessionService(AuthSessionRepository authSessionRepository) {
        this.authSessionRepository = authSessionRepository;
    }

    @Transactional
    public AuthSession createSession(UUID userId, Instant expiresAt) {
        AuthSession session = AuthSession.create(userId, expiresAt);
        return authSessionRepository.save(session);
    }

    @Transactional(readOnly = true)
    public boolean isSessionActive(UUID sessionId) {
        return authSessionRepository
                .findByIdAndRevokedAtIsNullAndExpiresAtAfter(
                        sessionId,
                        Instant.now()
                )
                .isPresent();
    }

    @Transactional
    public void revokeSession(UUID sessionId) {
        authSessionRepository.findById(sessionId)
                .ifPresent(AuthSession::revoke);
    }


    @Transactional
    public void updateSessionActivity(UUID sessionId) {
        authSessionRepository
                .findByIdAndRevokedAtIsNullAndExpiresAtAfter(
                        sessionId,
                        Instant.now()
                )
                .ifPresent(AuthSession::updateLastUsedAt);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeSessionForTokenReuse(UUID sessionId) {
        authSessionRepository.findById(sessionId)
                .ifPresent(AuthSession::revoke);
    }
}