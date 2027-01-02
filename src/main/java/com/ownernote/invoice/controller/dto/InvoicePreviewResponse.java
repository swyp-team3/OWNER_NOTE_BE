package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;

/**
 * 생략 가능한 필드: customerName, customerCompanyName, paymentDueDate, depositCoveredDate, customerNote
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoicePreviewResponse(
        String customerName,
        String customerCompanyName,
        LocalDate issuedDate,
        LocalDate paymentDueDate,
        InvoicePreviewBusiness business,
        List<InvoicePreviewItem> items,
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        Long deductionAmount,
        Long depositAmount,
        LocalDate depositCoveredDate,
        Long receivedAmount,
        Long invoiceAmount,
        String customerNote
) {
}
