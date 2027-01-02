package com.ownernote.estimate.exception;

import com.ownernote.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.http.HttpStatus;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum EstimateErrorCode implements ErrorCode {
    INVALID_ESTIMATE(HttpStatus.UNPROCESSABLE_CONTENT, "품목과 계약금을 확인해 주세요.", false),
    DEPOSIT_EXCEEDS_TOTAL(HttpStatus.UNPROCESSABLE_CONTENT, "계약금은 견적 합계를 넘을 수 없어요.", false);

    private final HttpStatus status;
    private final String message;
    private final boolean retryable;

    @Override
    public String code() {
        return name();
    }
}
