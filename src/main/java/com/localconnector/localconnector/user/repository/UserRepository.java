package com.localconnector.localconnector.user.repository;

import com.localconnector.localconnector.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByNormalizedEmail(String normalizedEmail);

    boolean existsByNormalizedEmail(String normalizedEmail);

    @Query("""
        SELECT u.id AS id,
               u.normalizedEmail AS normalizedEmail,
               u.passwordHash AS passwordHash,
               u.accountStatus AS accountStatus,
               u.role AS role
        FROM User u
        WHERE u.normalizedEmail = :normalizedEmail
        """)
    Optional<UserAuthenticationDetails> findAuthenticationDetailsByNormalizedEmail(
            @Param("normalizedEmail") String normalizedEmail);
}