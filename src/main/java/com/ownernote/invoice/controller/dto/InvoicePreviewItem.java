package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import com.ownernote.invoice.domain.InvoiceAdjustment;

import java.math.BigDecimal;

/**
 * 생략 가능한 필드: adjustmentType(견적 품목), unit
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoicePreviewItem(
        String name,
        AdjustmentType adjustmentType,
        BigDecimal quantity,
        String unit,
        Long unitPrice,
        VatType vatType,
        Long supplyAmount,
        Long vatAmount
) {

    public static InvoicePreviewItem from(EstimateItem item) {
        Money lineAmount = item.calculateLineAmount();
        return new InvoicePreviewItem(
                item.getName(),
                null,
                item.getQuantity(),
                item.getUnit(),
                item.getUnitPrice().amount(),
                item.getVatType(),
                item.getVatType().supplyAmountOf(lineAmount).amount(),
                item.getVatType().vatAmountOf(lineAmount).amount());
    }

    public static InvoicePreviewItem from(InvoiceAdjustment adjustment) {
        return new InvoicePreviewItem(
                adjustment.getTitle(),
                AdjustmentType.valueOf(adjustment.getAdjustmentType().name()),
                adjustment.getQuantity(),
                adjustment.getUnit(),
                adjustment.getUnitPrice().amount(),
                adjustment.getVatType(),
                adjustment.getSupplyAmount().amount(),
                adjustment.getVatAmount().amount());
    }
}
