package com.ownernote.auth.repository;

import com.ownernote.auth.domain.AuthSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

    Optional<AuthSession> findByAccessTokenHash(String accessTokenHash);

    Optional<SessionId> findByRefreshTokenHash(String refreshTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AuthSession> findByAuthSessionId(Long authSessionId);

    interface SessionId {

        Long getAuthSessionId();
    }
}
