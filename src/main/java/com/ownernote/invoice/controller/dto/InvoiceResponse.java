package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 생략 가능한 필드: paymentDueDate, customerNote
 * receivedAmountAtIssue와 invoiceAmount는 청구 당시 금액입니다. 현재 받을 돈은 remainingAmount입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceResponse(
        String invoiceId,
        String invoiceNumber,
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        Long invoiceAmount,
        List<InvoiceAdjustmentResponse> adjustments,
        LocalDate paymentDueDate,
        String customerNote,
        OffsetDateTime sendRequestedAt,
        Long receivedAmountAtIssue,
        LocalDate issuedDate,
        String estimateNumber,
        Long receivedAmount,
        Long remainingAmount,
        List<InvoicePayment> payments
) {
}
