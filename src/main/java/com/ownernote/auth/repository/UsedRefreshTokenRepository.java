package com.ownernote.auth.repository;

import com.ownernote.auth.domain.UsedRefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UsedRefreshTokenRepository extends JpaRepository<UsedRefreshToken, Long> {

    Optional<UsedRefreshToken> findByRefreshTokenHash(String refreshTokenHash);
}
