package com.ownernote.invoice.controller.dto;

import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;

public record SendInvoiceResponse(
        String dealId,
        DealStatus status,
        InvoiceResponse invoice
) {

    public static SendInvoiceResponse of(Deal deal, InvoiceResponse invoice) {
        return new SendInvoiceResponse(deal.getDealId().toString(), deal.getStatus(), invoice);
    }
}
