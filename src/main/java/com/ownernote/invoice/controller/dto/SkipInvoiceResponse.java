package com.ownernote.invoice.controller.dto;

import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;

public record SkipInvoiceResponse(
        String dealId,
        DealStatus status,
        Boolean invoiceSkipped
) {

    public static SkipInvoiceResponse from(Deal deal) {
        return new SkipInvoiceResponse(deal.getDealId().toString(), deal.getStatus(), deal.isInvoiceSkipped());
    }
}
