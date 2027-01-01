package com.ownernote.payment.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.controller.dto.DealStage;
import com.ownernote.invoice.controller.dto.InvoiceAction;

import java.time.OffsetDateTime;

/**
 * 생략 가능한 필드: workConfirmedAt, workCompletedAt, invoiceAction, fullyPaidAt
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaymentChangeResponse(
        PaymentResponse payment,
        String dealId,
        DealStage stage,
        OffsetDateTime workConfirmedAt,
        OffsetDateTime workCompletedAt,
        InvoiceAction invoiceAction,
        OffsetDateTime fullyPaidAt,
        Long receivedAmount,
        Long remainingAmount
) {
}
