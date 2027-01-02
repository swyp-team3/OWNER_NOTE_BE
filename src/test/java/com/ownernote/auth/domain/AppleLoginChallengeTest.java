package com.ownernote.auth.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class AppleLoginChallengeTest {

    @Test
    @DisplayName("일회용 값이 맞으면 한 번만 소비할 수 있다")
    void consumesMatchingNonceOnce() {
        Instant now = Instant.parse("2027-01-01T00:00:00Z");
        AppleLoginChallenge challenge = AppleLoginChallenge.create("challenge", "nonce", now.plusSeconds(30));

        assertThat(challenge.consume("wrong", now)).isFalse();
        assertThat(challenge.consume("nonce", now)).isTrue();
        assertThat(challenge.consume("nonce", now.plusSeconds(1))).isFalse();
    }

    @Test
    @DisplayName("만료 시각부터는 일회용 값이 맞아도 사용할 수 없다")
    void rejectsExpiredChallenge() {
        Instant expiresAt = Instant.parse("2027-01-01T00:00:00Z");
        AppleLoginChallenge challenge = AppleLoginChallenge.create("challenge", "nonce", expiresAt);

        assertThat(challenge.consume("nonce", expiresAt)).isFalse();
    }
}
