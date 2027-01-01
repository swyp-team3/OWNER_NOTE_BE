package com.ownernote.payment.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

/**
 * 생략 가능한 필드: paidDate
 * 입금일을 생략하면 서버가 한국 시간 기준 오늘로 기록합니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecordPaymentRequest(
        Long amount,
        LocalDate paidDate,
        PaymentMethod paymentMethod
) {
}
