package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

/**
 * 생략 가능한 필드: reason
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceAdjustmentRequest(
        AdjustmentType adjustmentType,
        String title,
        String reason,
        BigDecimal quantity,
        Long unitPrice
) {
}
