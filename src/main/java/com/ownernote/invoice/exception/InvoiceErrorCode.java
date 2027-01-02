package com.ownernote.invoice.exception;

import com.ownernote.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.http.HttpStatus;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum InvoiceErrorCode implements ErrorCode {
    INVALID_ADJUSTMENT(HttpStatus.UNPROCESSABLE_ENTITY, "조정 금액을 확인해 주세요.", false);

    private final HttpStatus status;
    private final String message;
    private final boolean retryable;

    @Override
    public String code() {
        return name();
    }
}
