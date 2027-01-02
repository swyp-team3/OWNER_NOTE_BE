package com.ownernote.common.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ownernote.common.controller.dto.ErrorResponse;
import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.exception.DealErrorCode;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GlobalExceptionHandlerTest {

    private static final String REQUEST_ID = "req-test";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final ListAppender<ILoggingEvent> logAppender = new ListAppender<>();
    private final Logger handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @BeforeEach
    void setUp() {
        MDC.put("requestId", REQUEST_ID);
        logAppender.start();
        handlerLogger.addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        MDC.remove("requestId");
        handlerLogger.detachAppender(logAppender);
        logAppender.stop();
    }

    private String loggedMessages() {
        return logAppender.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
    }

    private void dummy(String argument) {
    }

    private record PhoneRequest(String customerPhone) {

        public String getCustomerPhone() {
            return customerPhone;
        }
    }

    @Test
    @DisplayName("BusinessException은 에러 코드의 상태, 코드, 메시지, 재시도 여부로 응답한다")
    void handlesBusinessExceptionWithErrorCode() {
        ResponseEntity<ErrorResponse> response = handler.handleBusiness(new BusinessException(DealErrorCode.INVALID_DEAL_STATUS));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().error().code()).isEqualTo("INVALID_DEAL_STATUS");
        assertThat(response.getBody().error().message()).isEqualTo(DealErrorCode.INVALID_DEAL_STATUS.message());
        assertThat(response.getBody().error().retryable()).isFalse();
        assertThat(response.getBody().error().requestId()).isEqualTo(REQUEST_ID);
        assertThat(response.getBody().error().details()).isEmpty();
    }

    @Test
    @DisplayName("BusinessException에 담은 필드 오류는 details로 내려준다")
    void includesFieldErrorsAsDetails() {
        var detail = new FieldError("month", FieldErrorCode.INVALID_VALUE);

        ResponseEntity<ErrorResponse> response = handler.handleBusiness(
                new BusinessException(CommonErrorCode.VALIDATION_FAILED, List.of(detail)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().error().details()).containsExactly(detail);
    }

    @Test
    @DisplayName("내부 로그용 메시지를 담아도 응답 메시지는 에러 코드의 메시지를 쓴다")
    void keepsInternalMessageOutOfResponse() {
        var exception = new BusinessException(DealErrorCode.INVALID_DEAL_STATUS, "거래 상태를 ESTIMATE_SENT에서 WORK_COMPLETED(으)로 바꿀 수 없습니다.");

        ResponseEntity<ErrorResponse> response = handler.handleBusiness(exception);

        assertThat(exception.getMessage()).contains("ESTIMATE_SENT");
        assertThat(response.getBody().error().message()).isEqualTo(DealErrorCode.INVALID_DEAL_STATUS.message());
    }

    @Test
    @DisplayName("요청 파라미터 형식 오류는 400 VALIDATION_FAILED와 파라미터 이름을 내려준다")
    void handlesTypeMismatch() {
        var exception = new MethodArgumentTypeMismatchException("2026-13", String.class, "month", (MethodParameter) null, null);

        ResponseEntity<ErrorResponse> response = handler.handleTypeMismatch(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().error().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().error().details())
                .containsExactly(new FieldError("month", FieldErrorCode.INVALID_VALUE));
    }

    @Test
    @DisplayName("필수 요청 파라미터가 없으면 400 VALIDATION_FAILED와 REQUIRED를 내려준다")
    void handlesMissingParameter() {
        var exception = new MissingServletRequestParameterException("month", "String");

        ResponseEntity<ErrorResponse> response = handler.handleMissingParameter(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().error().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(response.getBody().error().details())
                .containsExactly(new FieldError("month", FieldErrorCode.REQUIRED));
    }

    @Test
    @DisplayName("본문 검증에 실패하면 로그에는 필드와 오류 코드만 남기고 사용자가 보낸 값은 남기지 않는다")
    void logsOnlyFieldAndCodeForInvalidBody() throws Exception {
        var bindingResult = new BeanPropertyBindingResult(new PhoneRequest("010-1234-5678"), "request");
        bindingResult.rejectValue("customerPhone", "Size");
        var parameter = new MethodParameter(getClass().getDeclaredMethod("dummy", String.class), 0);

        ResponseEntity<ErrorResponse> response = handler.handleInvalidBody(new MethodArgumentNotValidException(parameter, bindingResult));

        assertThat(response.getBody().error().details())
                .containsExactly(new FieldError("customerPhone", FieldErrorCode.MAX_LENGTH_EXCEEDED));
        assertThat(loggedMessages()).contains("customerPhone", "MAX_LENGTH_EXCEEDED").doesNotContain("010-1234-5678");
    }

    @Test
    @DisplayName("JSON을 읽을 수 없을 때 로그에는 원인 예외의 종류만 남기고 요청 본문의 값은 남기지 않는다")
    void logsOnlyCauseTypeForUnreadableJson() {
        var cause = new IllegalArgumentException("customerName=홍길동");
        var exception = new HttpMessageNotReadableException("JSON parse error: customerName=홍길동", cause, (HttpInputMessage) null);

        handler.handleUnreadableJson(exception);

        assertThat(loggedMessages()).contains("INVALID_JSON", "IllegalArgumentException").doesNotContain("홍길동");
    }

    @Test
    @DisplayName("JSON을 읽을 수 없으면 400 INVALID_JSON으로 응답한다")
    void handlesUnreadableJson() {
        var exception = new HttpMessageNotReadableException("broken", (HttpInputMessage) null);

        ResponseEntity<ErrorResponse> response = handler.handleUnreadableJson(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().error().code()).isEqualTo("INVALID_JSON");
    }

    @Test
    @DisplayName("지원하지 않는 미디어 타입은 415 UNSUPPORTED_MEDIA_TYPE으로 응답한다")
    void handlesUnsupportedMediaType() {
        var exception = new HttpMediaTypeNotSupportedException("text/plain");

        ResponseEntity<ErrorResponse> response = handler.handleUnsupportedMediaType(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getBody().error().code()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    @DisplayName("요청 크기를 넘으면 413 REQUEST_TOO_LARGE로 응답한다")
    void handlesTooLargeRequest() {
        ResponseEntity<ErrorResponse> response = handler.handleTooLarge(new MaxUploadSizeExceededException(1024));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody().error().code()).isEqualTo("REQUEST_TOO_LARGE");
    }

    @Test
    @DisplayName("존재하지 않는 경로는 404 RESOURCE_NOT_FOUND로 응답한다")
    void handlesUnknownPath() {
        var exception = new NoResourceFoundException(HttpMethod.GET, "/api/v1/nothing", null);

        ResponseEntity<ErrorResponse> response = handler.handleNotFound(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().error().code()).isEqualTo("RESOURCE_NOT_FOUND");
    }

    @Test
    @DisplayName("처리하지 못한 예외는 500 INTERNAL_ERROR로 응답하고 내부 메시지를 싣지 않는다")
    void hidesInternalMessageOfUnexpectedException() throws Exception {
        var exception = new IllegalStateException("비밀번호 = secret");

        ResponseEntity<ErrorResponse> response = handler.handleUnexpected(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().error().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().error().message()).doesNotContain("secret");
        assertThat(response.getBody().error().requestId()).isEqualTo(REQUEST_ID);
    }

    @Test
    @DisplayName("스프링이 처리하는 서블릿 예외는 500으로 바꾸지 않고 그대로 던진다")
    void rethrowsServletExceptions() {
        var exception = new ServletException("handled by spring");

        assertThatThrownBy(() -> handler.handleUnexpected(exception)).isSameAs(exception);
    }
}
