package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.global.domain.VatType;

import java.math.BigDecimal;

/**
 * 생략 가능한 필드: unit
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateItemResponse(
        String name,
        BigDecimal quantity,
        String unit,
        Long unitPrice,
        VatType vatType,
        Integer displayOrder,
        Long lineAmount
) {

    public static EstimateItemResponse from(EstimateItem item) {
        return new EstimateItemResponse(
                item.getName(),
                item.getQuantity(),
                item.getUnit(),
                item.getUnitPrice().amount(),
                item.getVatType(),
                item.getDisplayOrder(),
                item.calculateLineAmount().amount()
        );
    }
}
