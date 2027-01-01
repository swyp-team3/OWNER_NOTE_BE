package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.invoice.controller.dto.InvoiceAction;

import java.time.OffsetDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CompleteWorkResponse(
        String dealId,
        DealStatus status,
        OffsetDateTime workConfirmedAt,
        OffsetDateTime workCompletedAt,
        InvoiceAction invoiceAction,
        OffsetDateTime fullyPaidAt,
        Long receivedAmount,
        Long remainingAmount
) {
}
