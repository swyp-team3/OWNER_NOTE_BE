package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.estimate.controller.dto.EstimateResponse;

import java.time.LocalDate;

/**
 * 생략 가능한 필드: paymentDueDate
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceContextResponse(
        EstimateResponse estimate,
        Long receivedAmount,
        Long remainingAmount,
        LocalDate paymentDueDate
) {
}
