package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.estimate.domain.EstimateItem;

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
                toVatType(item),
                item.getDisplayOrder(),
                item.calculateLineAmount().amount()
        );
    }

    // API와 도메인의 이름이 달라서(NOT_APPLIED, NOT_APPLICABLE) 직접 짝지어 준다.
    private static VatType toVatType(EstimateItem item) {
        return switch (item.getVatType()) {
            case EXCLUSIVE -> VatType.EXCLUSIVE;
            case INCLUSIVE -> VatType.INCLUSIVE;
            case NOT_APPLICABLE -> VatType.NOT_APPLIED;
        };
    }
}
