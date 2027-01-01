package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.estimate.controller.dto.EstimateResponse;
import com.ownernote.invoice.controller.dto.InvoiceAction;
import com.ownernote.invoice.controller.dto.InvoiceResponse;
import com.ownernote.payment.controller.dto.PaymentResponse;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 생략 가능한 필드: workScheduledAt, paymentDueDate, workConfirmedAt, workCompletedAt,
 * invoiceAction, fullyPaidAt, invoiceId, invoice
 * sendRequestedAt은 첫 견적 발송 요청 시각입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DealDetailResponse(
        String dealId,
        String name,
        DealStatus status,
        OffsetDateTime workScheduledAt,
        LocalDate paymentDueDate,
        Long receivedAmount,
        Long remainingAmount,
        OffsetDateTime workConfirmedAt,
        OffsetDateTime workCompletedAt,
        InvoiceAction invoiceAction,
        OffsetDateTime fullyPaidAt,
        EstimateResponse estimate,
        String shareUrl,
        OffsetDateTime sendRequestedAt,
        List<PaymentResponse> payments,
        String invoiceId,
        InvoiceResponse invoice
) {
}
