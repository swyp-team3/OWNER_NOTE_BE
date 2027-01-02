package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * 생략 가능한 필드: paymentDueDate, customerNote
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoicePreviewRequest(
        @NotNull List<@NotNull @Valid InvoiceAdjustmentRequest> adjustments,
        LocalDate paymentDueDate,
        @NullOrNotBlank @Size(max = 1000) String customerNote
) {
}
