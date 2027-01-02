package com.ownernote.global.http;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class IdempotencyKeyTest {

    @ParameterizedTest
    @MethodSource("invalidKeys")
    @DisplayName("키가 없거나 비었거나 너무 길거나 공백이 들어 있으면 이유를 알려준다")
    void rejectsInvalidKey(String value, FieldErrorCode expected) {
        BusinessException exception = catchThrowableOfType(BusinessException.class, () -> new IdempotencyKey(value));

        assertThat(exception.getDetails()).containsExactly(new FieldError("Idempotency-Key", expected));
    }

    private static Stream<Arguments> invalidKeys() {
        return Stream.of(
                Arguments.of(null, FieldErrorCode.REQUIRED),
                Arguments.of(" ", FieldErrorCode.BLANK),
                Arguments.of("a".repeat(101), FieldErrorCode.MAX_LENGTH_EXCEEDED),
                Arguments.of("send 1", FieldErrorCode.INVALID_VALUE));
    }
}
