package com.ownernote.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UsedRefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long usedRefreshTokenId;

    @Column(nullable = false)
    private Long authSessionId;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    public static UsedRefreshToken from(AuthSession session) {
        UsedRefreshToken used = new UsedRefreshToken();
        used.authSessionId = session.getAuthSessionId();
        used.refreshTokenHash = session.getRefreshTokenHash();
        return used;
    }
}
