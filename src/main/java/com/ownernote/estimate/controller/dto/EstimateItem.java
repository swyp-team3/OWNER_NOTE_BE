package com.ownernote.estimate.controller.dto;

import java.math.BigDecimal;

/**
 * 키를 포함하고 값이 없을 때 null로 보내는 필드: name, quantity, unit, unitPrice, statedLineAmount, lineAmount
 */
public record EstimateItem(
        String name,
        BigDecimal quantity,
        String unit,
        Long unitPrice,
        Long statedLineAmount,
        Long lineAmount
) {
}
