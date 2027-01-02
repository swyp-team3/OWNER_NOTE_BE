package com.ownernote.common.exception;

import com.ownernote.common.controller.dto.FieldError;
import lombok.Getter;

import java.util.List;

@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<FieldError> details;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, List.of());
    }

    public BusinessException(ErrorCode errorCode, List<FieldError> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details;
    }

    /**
     * 로그에만 남기는 메시지를 함께 담는다. 응답 메시지는 항상 에러 코드의 메시지다.
     */
    public BusinessException(ErrorCode errorCode, String logMessage) {
        super(logMessage);
        this.errorCode = errorCode;
        this.details = List.of();
    }
}
