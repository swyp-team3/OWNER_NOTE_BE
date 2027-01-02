package com.ownernote.auth.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthSession extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long authSessionId;

    @Column(nullable = false)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 64)
    private String accessTokenHash;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    @Column(nullable = false)
    private Instant accessTokenExpiresAt;

    @Column(nullable = false)
    private Instant refreshTokenExpiresAt;

    private Instant endedAt;

    public boolean allowsAccessAt(Instant now) {
        return isActiveAt(now) && now.isBefore(accessTokenExpiresAt);
    }

    public boolean isActiveAt(Instant now) {
        return endedAt == null && now.isBefore(refreshTokenExpiresAt);
    }

    public boolean hasRefreshToken(String refreshTokenHash) {
        return this.refreshTokenHash.equals(refreshTokenHash);
    }

    public void end(Instant now) {
        if (isActiveAt(now)) {
            endedAt = now;
        }
    }

    public void rotate(String accessTokenHash, String refreshTokenHash, Instant accessTokenExpiresAt, Instant now) {
        if (!isActiveAt(now) || !now.isBefore(accessTokenExpiresAt) || hasRefreshToken(refreshTokenHash)) {
            throw new IllegalArgumentException("활성 세션에 새 토큰을 발급해야 합니다.");
        }
        setTokens(accessTokenHash, refreshTokenHash, accessTokenExpiresAt);
    }

    public static AuthSession create(Long memberId, String accessTokenHash, String refreshTokenHash,
                                     Instant accessTokenExpiresAt, Instant refreshTokenExpiresAt) {
        AuthSession session = new AuthSession();
        session.memberId = memberId;
        session.refreshTokenExpiresAt = refreshTokenExpiresAt;
        session.setTokens(accessTokenHash, refreshTokenHash, accessTokenExpiresAt);
        return session;
    }

    private void setTokens(String accessTokenHash, String refreshTokenHash, Instant accessTokenExpiresAt) {
        if (accessTokenExpiresAt.isAfter(refreshTokenExpiresAt)) {
            throw new IllegalArgumentException("액세스 토큰은 세션보다 오래 유효할 수 없습니다.");
        }
        if (accessTokenHash.equals(refreshTokenHash)) {
            throw new IllegalArgumentException("액세스 토큰과 갱신 토큰은 서로 달라야 합니다.");
        }
        this.accessTokenHash = accessTokenHash;
        this.refreshTokenHash = refreshTokenHash;
        this.accessTokenExpiresAt = accessTokenExpiresAt;
    }
}
