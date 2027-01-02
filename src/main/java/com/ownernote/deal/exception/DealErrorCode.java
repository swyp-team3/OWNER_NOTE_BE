package com.ownernote.deal.exception;

import com.ownernote.common.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import org.springframework.http.HttpStatus;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum DealErrorCode implements ErrorCode {
    INVALID_DEAL_STATUS(HttpStatus.CONFLICT, "현재 거래 단계에서는 처리할 수 없어요.", false),
    INVOICE_ALREADY_ISSUED(HttpStatus.CONFLICT, "이미 발행한 청구서가 있어요.", false),
    WORK_SCHEDULE_ALREADY_SET(HttpStatus.CONFLICT, "이미 작업 일정이 있어요. 한 번 정한 일정은 바꿀 수 없어요.", false),
    PAST_DUE_DATE(HttpStatus.UNPROCESSABLE_ENTITY, "오늘 또는 이후 날짜를 선택해 주세요.", false);

    private final HttpStatus status;
    private final String message;
    private final boolean retryable;

    @Override
    public String code() {
        return name();
    }
}
