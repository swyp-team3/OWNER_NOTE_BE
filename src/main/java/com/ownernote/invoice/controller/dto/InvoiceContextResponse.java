package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.Deal;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.global.domain.Money;

import java.time.LocalDate;
import java.util.List;

/**
 * 생략 가능한 필드: customerName, customerCompanyName, paymentDueDate
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceContextResponse(
        String dealId,
        String dealName,
        String estimateId,
        String customerName,
        String customerCompanyName,
        LocalDate estimateAcceptedDate,
        LocalDate workCompletedDate,
        Long estimateTotalAmount,
        List<InvoiceContextPayment> payments,
        Long receivedAmount,
        Long remainingAmount,
        LocalDate paymentDueDate
) {

    public static InvoiceContextResponse of(
            Deal deal,
            Estimate estimate,
            List<InvoiceContextPayment> payments,
            Money receivedAmount,
            Money remainingAmount
    ) {
        return new InvoiceContextResponse(
                deal.getDealId().toString(),
                deal.getName(),
                estimate.getEstimateId().toString(),
                estimate.getCustomerName(),
                estimate.getCustomerCompanyName(),
                estimate.getAcceptedAt().toLocalDate(),
                deal.getCompletedAt().toLocalDate(),
                estimate.getTotalAmount().amount(),
                payments,
                receivedAmount.amount(),
                remainingAmount.amount(),
                deal.getPaymentDueDate());
    }
}
