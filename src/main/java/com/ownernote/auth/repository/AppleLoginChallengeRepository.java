package com.ownernote.auth.repository;

import com.ownernote.auth.domain.AppleLoginChallenge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface AppleLoginChallengeRepository extends JpaRepository<AppleLoginChallenge, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AppleLoginChallenge> findByChallengeId(String challengeId);
}
