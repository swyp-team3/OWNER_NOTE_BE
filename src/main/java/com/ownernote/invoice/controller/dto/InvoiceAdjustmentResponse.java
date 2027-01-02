package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.domain.VatType;
import com.ownernote.invoice.domain.InvoiceAdjustment;

import java.math.BigDecimal;

/**
 * 생략 가능한 필드: reason
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceAdjustmentResponse(
        AdjustmentType adjustmentType,
        String title,
        String reason,
        BigDecimal quantity,
        Long unitPrice,
        VatType vatType,
        Long supplyAmount,
        Long vatAmount,
        Long amount
) {

    public static InvoiceAdjustmentResponse from(InvoiceAdjustment adjustment) {
        return new InvoiceAdjustmentResponse(
                AdjustmentType.valueOf(adjustment.getAdjustmentType().name()),
                adjustment.getTitle(),
                adjustment.getReason(),
                adjustment.getQuantity(),
                adjustment.getUnitPrice().amount(),
                adjustment.getVatType(),
                adjustment.getSupplyAmount().amount(),
                adjustment.getVatAmount().amount(),
                adjustment.getAmount().amount());
    }
}
