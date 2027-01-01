package com.ownernote.auth.controller.dto;

public record SessionTokens(
        String tokenType,
        String accessToken,
        Integer accessTokenExpiresIn,
        String refreshToken,
        Integer refreshTokenExpiresIn
) {
}
