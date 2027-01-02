package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.SessionTokens;
import com.ownernote.auth.domain.AuthSession;
import com.ownernote.auth.domain.UsedRefreshToken;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.auth.repository.AuthSessionRepository.SessionId;
import com.ownernote.auth.repository.UsedRefreshTokenRepository;
import com.ownernote.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SessionTokenService {

    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthSessionRepository sessions;
    private final MemberRepository members;
    private final UsedRefreshTokenRepository usedTokens;
    private final TransactionTemplate transaction;

    public Long authenticate(String accessToken) {
        return sessions.findByAccessTokenHash(hash(accessToken))
                .filter(session -> session.allowsAccessAt(Instant.now()))
                .map(AuthSession::getMemberId)
                .filter(members::existsById)
                .orElseThrow(() -> new AuthException(AuthError.UNAUTHENTICATED));
    }

    public SessionTokens issue(Long memberId) {
        Instant now = Instant.now();
        TokenPair pair = new TokenPair(generateToken(), generateToken());
        Instant accessExpiresAt = now.plus(ACCESS_TOKEN_LIFETIME);
        Instant refreshExpiresAt = now.plus(REFRESH_TOKEN_LIFETIME);

        sessions.save(AuthSession.create(memberId, hash(pair.accessToken()), hash(pair.refreshToken()),
                accessExpiresAt, refreshExpiresAt));
        return response(pair, now, accessExpiresAt, refreshExpiresAt);
    }

    public SessionTokens refresh(String refreshToken) {
        String refreshTokenHash = hash(refreshToken);
        SessionTokens result = transaction.execute(status -> lockSession(refreshTokenHash)
                .map(session -> rotate(session, refreshTokenHash))
                .orElse(null));
        if (result == null) {
            throw new AuthException(AuthError.REFRESH_TOKEN_INVALID);
        }
        return result;
    }

    @Transactional
    public void logout(String refreshToken) {
        String refreshTokenHash = hash(refreshToken);
        sessions.findByRefreshTokenHash(refreshTokenHash)
                .map(SessionId::getAuthSessionId)
                .flatMap(sessions::findByAuthSessionId)
                .filter(session -> session.hasRefreshToken(refreshTokenHash))
                .ifPresent(session -> {
                    MDC.put("memberId", session.getMemberId().toString());
                    session.end(Instant.now());
                });
    }

    private Optional<AuthSession> lockSession(String refreshTokenHash) {
        return sessions.findByRefreshTokenHash(refreshTokenHash)
                .map(SessionId::getAuthSessionId)
                .or(() -> usedTokens.findByRefreshTokenHash(refreshTokenHash).map(UsedRefreshToken::getAuthSessionId))
                .flatMap(sessions::findByAuthSessionId);
    }

    private SessionTokens rotate(AuthSession session, String refreshTokenHash) {
        Instant now = Instant.now();
        if (!session.isActiveAt(now) || !members.existsById(session.getMemberId())) {
            return null;
        }
        MDC.put("memberId", session.getMemberId().toString());
        if (!session.hasRefreshToken(refreshTokenHash)) {
            session.end(now);
            return null;
        }

        TokenPair pair = new TokenPair(generateToken(), generateToken());
        Instant refreshExpiresAt = session.getRefreshTokenExpiresAt();
        Instant accessExpiresAt = now.plus(ACCESS_TOKEN_LIFETIME);
        if (accessExpiresAt.isAfter(refreshExpiresAt)) {
            accessExpiresAt = refreshExpiresAt;
        }
        usedTokens.save(UsedRefreshToken.from(session));
        session.rotate(hash(pair.accessToken()), hash(pair.refreshToken()), accessExpiresAt, now);
        return response(pair, now, accessExpiresAt, refreshExpiresAt);
    }

    private SessionTokens response(TokenPair pair, Instant now, Instant accessExpiresAt, Instant refreshExpiresAt) {
        int accessSeconds = Math.max(1, (int) Duration.between(now, accessExpiresAt).toSeconds());
        int refreshSeconds = Math.max(1, (int) Duration.between(now, refreshExpiresAt).toSeconds());
        return new SessionTokens("Bearer", pair.accessToken(), accessSeconds, pair.refreshToken(), refreshSeconds);
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", exception);
        }
    }

    private record TokenPair(String accessToken, String refreshToken) {
    }
}
