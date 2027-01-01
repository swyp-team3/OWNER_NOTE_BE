package com.ownernote.auth.controller.dto;

public record AppleChallenge(
        String challengeId,
        String nonce,
        Integer expiresIn
) {
}
