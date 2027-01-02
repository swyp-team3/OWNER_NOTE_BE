package com.ownernote.common.controller;

import com.ownernote.auth.service.AuthError;
import com.ownernote.auth.service.AuthException;
import com.ownernote.common.controller.dto.ErrorDetail;
import com.ownernote.common.controller.dto.ErrorResponse;
import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.common.exception.ErrorCode;
import jakarta.servlet.ServletException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String REQUEST_ID_MDC_KEY = "requestId";

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        if (errorCode.status().is5xxServerError()) {
            log.error("[{}] {}", errorCode.code(), exception.getMessage(), exception);
        } else {
            log.warn("[{}] {}", errorCode.code(), exception.getMessage());
        }
        String retryAfter = exception instanceof AuthException auth ? auth.getRetryAfter() : null;
        return respond(errorCode, exception.getDetails(), retryAfter);
    }

    @ExceptionHandler({TransientDataAccessException.class, CannotCreateTransactionException.class})
    public ResponseEntity<ErrorResponse> handleUnavailable(Exception exception) {
        log.error("[{}] 데이터 접근 중 일시적인 오류", AuthError.AUTH_TEMPORARILY_UNAVAILABLE.code(), exception);
        return respond(AuthError.AUTH_TEMPORARILY_UNAVAILABLE, List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return invalidField(exception.getName(), FieldErrorCode.INVALID_VALUE);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException exception) {
        return invalidField(exception.getParameterName(), FieldErrorCode.REQUIRED);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleInvalidBody(MethodArgumentNotValidException exception) {
        List<FieldError> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), toFieldErrorCode(error.getCode())))
                .toList();
        // 예외 메시지에는 사용자가 보낸 값(rejected value)이 들어가므로 필드와 오류 코드만 남긴다.
        log.warn("[{}] 검증 실패 {}", CommonErrorCode.VALIDATION_FAILED.code(), details);
        return respond(CommonErrorCode.VALIDATION_FAILED, details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableJson(HttpMessageNotReadableException exception) {
        // 예외 메시지에는 요청 본문의 값이 들어갈 수 있어 원인 예외의 종류만 남긴다.
        log.warn("[{}] 요청 본문을 읽을 수 없습니다. 원인: {}",
                CommonErrorCode.INVALID_JSON.code(),
                NestedExceptionUtils.getMostSpecificCause(exception).getClass().getSimpleName());
        return respond(CommonErrorCode.INVALID_JSON, List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException exception) {
        log.warn("[{}] {}", CommonErrorCode.UNSUPPORTED_MEDIA_TYPE.code(), exception.getMessage());
        return respond(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE, List.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException exception) {
        log.warn("[{}] {}", CommonErrorCode.REQUEST_TOO_LARGE.code(), exception.getMessage());
        return respond(CommonErrorCode.REQUEST_TOO_LARGE, List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException exception) {
        log.warn("[{}] {}", CommonErrorCode.RESOURCE_NOT_FOUND.code(), exception.getMessage());
        return respond(CommonErrorCode.RESOURCE_NOT_FOUND, List.of());
    }

    /**
     * 스프링이 기본 응답을 만드는 서블릿 예외(지원하지 않는 HTTP 메서드 등)는 다시 던져 500으로 바꾸지 않는다.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) throws Exception {
        if (exception instanceof ServletException) {
            throw exception;
        }
        return handleInternalError(exception);
    }

    public ResponseEntity<ErrorResponse> handleInternalError(Exception exception) {
        log.error("[{}] 처리하지 못한 예외", CommonErrorCode.INTERNAL_ERROR.code(), exception);
        return respond(CommonErrorCode.INTERNAL_ERROR, List.of());
    }

    private FieldErrorCode toFieldErrorCode(String constraint) {
        return switch (constraint == null ? "" : constraint) {
            case "NotNull", "ValidDepositAmount" -> FieldErrorCode.REQUIRED;
            case "NotBlank", "NotEmpty" -> FieldErrorCode.BLANK;
            case "Size", "Length" -> FieldErrorCode.MAX_LENGTH_EXCEEDED;
            default -> FieldErrorCode.INVALID_VALUE;
        };
    }

    private ResponseEntity<ErrorResponse> invalidField(String field, FieldErrorCode fieldErrorCode) {
        FieldError detail = new FieldError(field, fieldErrorCode);
        // 예외 메시지에는 사용자가 보낸 값이 들어가므로 필드와 오류 코드만 남긴다.
        log.warn("[{}] 검증 실패 {}", CommonErrorCode.VALIDATION_FAILED.code(), List.of(detail));
        return respond(CommonErrorCode.VALIDATION_FAILED, List.of(detail));
    }

    private ResponseEntity<ErrorResponse> respond(ErrorCode errorCode, List<FieldError> details) {
        return respond(errorCode, details, null);
    }

    private ResponseEntity<ErrorResponse> respond(ErrorCode errorCode, List<FieldError> details, String retryAfter) {
        ErrorDetail detail = new ErrorDetail(
                errorCode.code(),
                errorCode.message(),
                MDC.get(REQUEST_ID_MDC_KEY),
                errorCode.retryable(),
                details);

        ResponseEntity.BodyBuilder response = ResponseEntity.status(errorCode.status());
        if (errorCode == CommonErrorCode.UNAUTHENTICATED || errorCode == AuthError.UNAUTHENTICATED) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        if (retryAfter != null) {
            response.header(HttpHeaders.RETRY_AFTER, retryAfter);
        }
        return response.body(new ErrorResponse(detail));
    }
}
