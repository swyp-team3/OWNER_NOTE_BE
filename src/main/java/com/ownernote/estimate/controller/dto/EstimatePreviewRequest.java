package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 생략 가능한 필드: depositAmount
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@ValidDepositAmount
public record EstimatePreviewRequest(
        @NotBlank @Size(max = 100) String title,
        @NotEmpty List<@NotNull @Valid EstimateItemRequest> items,
        @NotNull VatType vatType,
        @NotNull DepositType depositType,
        @PositiveOrZero @Max(MAX_AMOUNT) Long depositAmount
) implements DepositTerms {
}
