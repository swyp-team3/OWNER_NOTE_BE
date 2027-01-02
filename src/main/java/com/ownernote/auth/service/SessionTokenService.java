package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.SessionTokens;
import com.ownernote.auth.domain.AuthSession;
import com.ownernote.auth.domain.UsedRefreshToken;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.auth.repository.UsedRefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Component
@RequiredArgsConstructor
public class SessionTokenService {

    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthSessionRepository sessions;
    private final UsedRefreshTokenRepository usedTokens;

    public SessionTokens issue(Long memberId) {
        Instant now = Instant.now();
        TokenPair pair = new TokenPair(generateToken(), generateToken());
        Instant accessExpiresAt = now.plus(ACCESS_TOKEN_LIFETIME);
        Instant refreshExpiresAt = now.plus(REFRESH_TOKEN_LIFETIME);

        sessions.save(AuthSession.create(memberId, hash(pair.accessToken()), hash(pair.refreshToken()),
                accessExpiresAt, refreshExpiresAt));
        return response(pair, now, accessExpiresAt, refreshExpiresAt);
    }

    SessionTokens rotate(AuthSession session, Instant now) {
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

    static String hash(String token) {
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
