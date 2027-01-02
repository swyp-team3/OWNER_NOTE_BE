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
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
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
        return invalidField(exception.getName(), FieldErrorCode.INVALID_VALUE, exception);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException exception) {
        return invalidField(exception.getParameterName(), FieldErrorCode.REQUIRED, exception);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableJson(HttpMessageNotReadableException exception) {
        log.warn("[{}] {}", CommonErrorCode.INVALID_JSON.code(), exception.getMessage());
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

    private ResponseEntity<ErrorResponse> invalidField(String field, FieldErrorCode fieldErrorCode, Exception exception) {
        log.warn("[{}] {}", CommonErrorCode.VALIDATION_FAILED.code(), exception.getMessage());
        return respond(CommonErrorCode.VALIDATION_FAILED, List.of(new FieldError(field, fieldErrorCode)));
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

        ResponseEntity.BodyBuilder response = ResponseEntity.status(errorCode.status())
                .cacheControl(CacheControl.noStore());
        if (errorCode == CommonErrorCode.UNAUTHENTICATED || errorCode == AuthError.UNAUTHENTICATED) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        if (retryAfter != null) {
            response.header(HttpHeaders.RETRY_AFTER, retryAfter);
        }
        return response.body(new ErrorResponse(detail));
    }
}
