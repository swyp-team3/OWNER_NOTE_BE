package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import com.ownernote.estimate.domain.DepositType;
import java.time.LocalDate;
import java.util.List;

/**
 * 생략 가능한 필드: customer, workAddress, workScheduledDate, depositAmount, paymentDueDate, customerNote
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateCopyResponse(
        String title,
        EstimateCustomerRequest customer,
        String workAddress,
        LocalDate workScheduledDate,
        List<EstimateItemRequest> items,
        DepositType depositType,
        Long depositAmount,
        LocalDate paymentDueDate,
        String customerNote
) {
}
