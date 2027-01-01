package com.ownernote.invoice.controller.dto;

import java.util.List;

public record InvoicePreviewResponse(
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        Long receivedAmount,
        Long invoiceAmount,
        List<InvoiceAdjustmentResponse> adjustments
) {
}
