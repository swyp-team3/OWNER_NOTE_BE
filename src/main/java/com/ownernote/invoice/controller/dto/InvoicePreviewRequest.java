package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

/**
 * 생략 가능한 필드: paymentDueDate, customerNote
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoicePreviewRequest(
        String estimateId,
        List<InvoiceAdjustmentRequest> adjustments,
        LocalDate paymentDueDate,
        String customerNote
) {
}
