package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.domain.VatType;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 생략 가능한 필드: unit, catalogItemId
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateItemRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @Positive @Digits(integer = 9, fraction = 1) BigDecimal quantity,
        @NullOrNotBlank @Size(max = 20) String unit,
        @NotNull @PositiveOrZero @Max(DepositTerms.MAX_AMOUNT) Long unitPrice,
        @NotNull VatType vatType,
        @Pattern(regexp = "\\S+") String catalogItemId
) {
}
