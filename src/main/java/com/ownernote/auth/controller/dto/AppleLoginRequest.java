package com.ownernote.auth.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 생략 가능한 필드: fullName
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AppleLoginRequest(
        String challengeId,
        String identityToken,
        String authorizationCode,
        AppleFullName fullName
) {
}
