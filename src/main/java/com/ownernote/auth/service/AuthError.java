package com.ownernote.auth.service;

import com.ownernote.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.http.HttpStatus;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum AuthError implements ErrorCode {
    INVALID_JSON(HttpStatus.BAD_REQUEST, "JSON 요청 본문을 확인해 주세요.", false),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요.", false),
    INVALID_PROVIDER_CREDENTIAL(HttpStatus.UNAUTHORIZED, "소셜 로그인을 다시 진행해 주세요.", false),
    APPLE_CHALLENGE_INVALID(HttpStatus.UNAUTHORIZED, "Apple 로그인을 처음부터 다시 진행해 주세요.", false),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요.", false),
    REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요.", false),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 정보를 찾을 수 없어요.", false),
    REQUEST_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "인증 요청이 너무 큽니다.", false),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "JSON 형식으로 요청해 주세요.", false),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 시도해 주세요.", true),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "로그인 중 오류가 발생했어요.", false),
    SOCIAL_PROVIDER_ERROR(HttpStatus.BAD_GATEWAY, "소셜 로그인 응답을 확인할 수 없어요.", false),
    AUTH_TEMPORARILY_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "잠시 후 다시 로그인해 주세요.", false),
    SOCIAL_PROVIDER_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "로그인 확인에 시간이 오래 걸렸어요. 로그인을 다시 시작해 주세요.", false);

    private final HttpStatus status;
    private final String message;
    private final boolean retryable;

    @Override
    public String code() {
        return name();
    }
}
