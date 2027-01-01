package com.ownernote.auth.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 생략 가능한 필드: familyName, givenName
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AppleFullName(
        String familyName,
        String givenName
) {
}
