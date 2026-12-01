package com.localconnector.localconnector.auth.repository;

import com.localconnector.localconnector.auth.entity.AuthSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

import java.time.Instant;
import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {
    Optional<AuthSession> findByIdAndRevokedAtIsNullAndExpiresAtAfter(
            UUID id,
            Instant currentTime
    );
}