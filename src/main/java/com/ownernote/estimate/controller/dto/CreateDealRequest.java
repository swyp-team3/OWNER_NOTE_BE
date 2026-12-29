package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 생략 가능한 필드: customer, workAddress, workScheduledAt, depositAmount, paymentDueDate, customerNote, message, supplier
 * supplier는 이 견적서에만 적용합니다. 고객 정보는 생략할 수 있습니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@ValidDepositAmount
public record CreateDealRequest(
        @NotBlank @Size(max = 100) String title,
        @Valid EstimateCustomerRequest customer,
        @NullOrNotBlank @Size(max = 255) String workAddress,
        OffsetDateTime workScheduledAt,
        @NotEmpty List<@NotNull @Valid EstimateItemRequest> items,
        @NotNull VatType vatType,
        @NotNull DepositType depositType,
        @PositiveOrZero @Max(MAX_AMOUNT) Long depositAmount,
        LocalDate paymentDueDate,
        @NullOrNotBlank @Size(max = 1000) String customerNote,
        @NotNull SendChannel channel,
        @NullOrNotBlank @Size(max = 500) String message,
        @Valid SupplierSnapshot supplier
) implements DepositTerms {
}
