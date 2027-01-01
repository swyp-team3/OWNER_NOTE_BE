package com.ownernote.common.controller;

import com.ownernote.common.controller.dto.ErrorDetail;
import com.ownernote.common.controller.dto.ErrorResponse;
import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.InvalidRequestException;
import org.slf4j.MDC;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String REQUEST_ID_MDC_KEY = "requestId";
    private static final String VALIDATION_FAILED_CODE = "VALIDATION_FAILED";
    private static final String VALIDATION_FAILED_MESSAGE = "입력 내용을 확인해 주세요.";

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequest(InvalidRequestException exception) {
        return validationFailed(exception.getField());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return validationFailed(exception.getName());
    }

    private ResponseEntity<ErrorResponse> validationFailed(String field) {
        ErrorDetail detail = new ErrorDetail(
                VALIDATION_FAILED_CODE,
                VALIDATION_FAILED_MESSAGE,
                MDC.get(REQUEST_ID_MDC_KEY),
                false,
                List.of(new FieldError(field, FieldErrorCode.INVALID_VALUE)));

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .cacheControl(CacheControl.noStore())
                .body(new ErrorResponse(detail));
    }
}
