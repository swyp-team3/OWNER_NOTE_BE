package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;

/**
 * 생략 가능한 필드: invoiceAction, invoice, shareUrl
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SendInvoiceResponse(
        String dealId,
        DealStatus status,
        InvoiceAction invoiceAction,
        InvoiceResponse invoice,
        String shareUrl
) {
}
