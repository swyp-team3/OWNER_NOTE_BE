package com.ownernote.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.http.HttpStatus;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum CommonErrorCode implements ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력 내용을 확인해 주세요.", false),
    INVALID_JSON(HttpStatus.BAD_REQUEST, "요청 내용을 읽을 수 없어요. 다시 확인해 주세요.", false),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요.", false),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 정보를 찾을 수 없어요.", false),
    REQUEST_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "요청이 너무 커요. 줄여서 다시 시도해 주세요.", false),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "JSON 형식으로 요청해 주세요.", false),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에 문제가 생겼어요. 잠시 후 다시 시도해 주세요.", false);

    private final HttpStatus status;
    private final String message;
    private final boolean retryable;

    @Override
    public String code() {
        return name();
    }
}
