package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.domain.VatType;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 생략 가능한 필드: reason, unit
 * 단가는 부가세 유형이 별도이면 부가세를 뺀 금액, 포함이면 부가세를 포함한 금액입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceAdjustmentRequest(
        @NotNull AdjustmentType adjustmentType,
        @NotBlank @Size(max = 100) String title,
        @NullOrNotBlank @Size(max = 500) String reason,
        @NotNull @Positive @Digits(integer = 9, fraction = 1) BigDecimal quantity,
        @NullOrNotBlank @Size(max = 20) String unit,
        @NotNull @PositiveOrZero @Max(InvoiceAdjustmentRequest.MAX_UNIT_PRICE) Long unitPrice,
        @NotNull VatType vatType
) {

    static final long MAX_UNIT_PRICE = 9_007_199_254_740_991L;
}
