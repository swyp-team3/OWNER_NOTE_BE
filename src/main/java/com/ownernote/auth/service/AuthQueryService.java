package com.ownernote.auth.service;

import com.ownernote.auth.domain.AuthSession;
import com.ownernote.auth.repository.AppleLoginChallengeRepository;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthQueryService {

    private final AuthSessionRepository sessions;
    private final MemberRepository members;
    private final AppleLoginChallengeRepository challenges;

    public Long authenticate(String accessToken) {
        return sessions.findByAccessTokenHash(SessionTokenService.hash(accessToken))
                .filter(session -> session.allowsAccessAt(Instant.now()))
                .map(AuthSession::getMemberId)
                .filter(members::existsById)
                .orElseThrow(() -> new AuthException(AuthError.UNAUTHENTICATED));
    }

    public void requireAvailableAppleChallenge(String challengeId) {
        challenges.findById(challengeId)
                .filter(challenge -> challenge.isAvailableAt(Instant.now()))
                .orElseThrow(() -> new AuthException(AuthError.APPLE_CHALLENGE_INVALID));
    }
}
