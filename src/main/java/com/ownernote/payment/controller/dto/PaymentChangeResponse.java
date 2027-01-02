package com.ownernote.payment.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;

import java.time.OffsetDateTime;

/**
 * 생략 가능한 필드: workConfirmedAt, workCompletedAt, fullyPaidAt
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentChangeResponse(
        PaymentResponse payment,
        String dealId,
        DealStatus status,
        OffsetDateTime workConfirmedAt,
        OffsetDateTime workCompletedAt,
        Boolean invoiceSkipped,
        OffsetDateTime fullyPaidAt,
        Long receivedAmount,
        Long remainingAmount
) {
}
