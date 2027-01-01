package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.controller.dto.DealStage;

/**
 * 생략 가능한 필드: invoice, shareUrl
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SendInvoiceResponse(
        String dealId,
        DealStage stage,
        InvoiceAction invoiceAction,
        InvoiceResponse invoice,
        String shareUrl
) {
}
