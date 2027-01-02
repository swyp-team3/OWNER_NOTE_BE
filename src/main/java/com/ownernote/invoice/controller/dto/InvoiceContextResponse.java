package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

/**
 * 생략 가능한 필드: customerName, customerCompanyName, paymentDueDate
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceContextResponse(
        String dealId,
        String dealName,
        String estimateId,
        String customerName,
        String customerCompanyName,
        LocalDate estimateAcceptedDate,
        LocalDate workCompletedDate,
        Long estimateTotalAmount,
        List<InvoiceContextPayment> payments,
        Long receivedAmount,
        Long remainingAmount,
        LocalDate paymentDueDate
) {
}
