package com.ownernote.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppleLoginChallenge {

    @Id
    @Column(length = 128)
    private String challengeId;

    @Column(nullable = false, length = 128)
    private String nonce;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant consumedAt;

    public static AppleLoginChallenge create(String challengeId, String nonce, Instant expiresAt) {
        AppleLoginChallenge challenge = new AppleLoginChallenge();
        challenge.challengeId = challengeId;
        challenge.nonce = nonce;
        challenge.expiresAt = expiresAt;
        return challenge;
    }

    public boolean isAvailableAt(Instant now) {
        return consumedAt == null && now.isBefore(expiresAt);
    }

    public boolean consume(String nonce, Instant now) {
        if (!isAvailableAt(now) || !this.nonce.equals(nonce)) {
            return false;
        }
        consumedAt = now;
        return true;
    }
}
