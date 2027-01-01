package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.invoice.controller.dto.InvoiceResponse;

/**
 * 생략 가능한 필드: invoice
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SharedDocumentResponse(
        SharedEstimate estimate,
        InvoiceResponse invoice
) {
}
