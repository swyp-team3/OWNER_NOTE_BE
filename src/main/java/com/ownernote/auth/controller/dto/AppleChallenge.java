package com.ownernote.auth.controller.dto;

import com.ownernote.auth.domain.AppleLoginChallenge;

public record AppleChallenge(
        String challengeId,
        String nonce,
        Integer expiresIn
) {
    public static AppleChallenge of(AppleLoginChallenge challenge, int expiresIn) {
        return new AppleChallenge(challenge.getChallengeId(), challenge.getNonce(), expiresIn);
    }
}
