package com.ownernote.global.http;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 같은 요청을 다시 보냈는지 구분하는 {@code Idempotency-Key} 헤더 값.
 */
public record IdempotencyKey(String value) {

    public static final String HEADER = "Idempotency-Key";
    public static final int MAX_LENGTH = 100;

    private static final Pattern NO_WHITESPACE = Pattern.compile("\\S+");

    public IdempotencyKey {
        if (value == null) {
            throw invalid(FieldErrorCode.REQUIRED);
        }
        if (value.isBlank()) {
            throw invalid(FieldErrorCode.BLANK);
        }
        if (value.length() > MAX_LENGTH) {
            throw invalid(FieldErrorCode.MAX_LENGTH_EXCEEDED);
        }
        if (!NO_WHITESPACE.matcher(value).matches()) {
            throw invalid(FieldErrorCode.INVALID_VALUE);
        }
    }

    private static BusinessException invalid(FieldErrorCode code) {
        return new BusinessException(CommonErrorCode.VALIDATION_FAILED, List.of(new FieldError(HEADER, code)));
    }
}
