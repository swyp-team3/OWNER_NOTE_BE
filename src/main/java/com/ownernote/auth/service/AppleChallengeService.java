package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.AppleChallenge;
import com.ownernote.auth.domain.AppleLoginChallenge;
import com.ownernote.auth.repository.AppleLoginChallengeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AppleChallengeService {

    private static final int EXPIRES_IN = 300;

    private final AppleLoginChallengeRepository challenges;

    public AppleChallenge issue() {
        AppleLoginChallenge challenge = AppleLoginChallenge.create(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), Instant.now().plusSeconds(EXPIRES_IN));
        challenges.save(challenge);
        return new AppleChallenge(challenge.getChallengeId(), challenge.getNonce(), EXPIRES_IN);
    }

    public void requireAvailable(String challengeId) {
        challenges.findById(challengeId)
                .filter(challenge -> challenge.isAvailableAt(Instant.now()))
                .orElseThrow(() -> new AuthException(AuthError.APPLE_CHALLENGE_INVALID));
    }

    @Transactional
    public void consume(String challengeId, String nonce) {
        AppleLoginChallenge challenge = challenges.findByChallengeId(challengeId)
                .orElseThrow(() -> new AuthException(AuthError.APPLE_CHALLENGE_INVALID));
        if (!challenge.consume(nonce, Instant.now())) {
            throw new AuthException(AuthError.APPLE_CHALLENGE_INVALID);
        }
    }
}
