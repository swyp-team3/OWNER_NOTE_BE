package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 생략 가능한 필드: customer, workAddress, workScheduledAt, depositAmount, paymentDueDate, customerNote
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateCopyResponse(
        String title,
        EstimateCustomerRequest customer,
        String workAddress,
        OffsetDateTime workScheduledAt,
        List<EstimateItemRequest> items,
        VatType vatType,
        DepositType depositType,
        Long depositAmount,
        LocalDate paymentDueDate,
        String customerNote
) {
}
