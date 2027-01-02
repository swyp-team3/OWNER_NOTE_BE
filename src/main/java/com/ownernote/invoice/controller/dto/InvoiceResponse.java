package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.Deal;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.domain.Invoice;
import com.ownernote.payment.domain.Payment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 생략 가능한 필드: paymentDueDate, customerNote
 * receivedAmountAtIssue와 invoiceAmount는 청구 당시 금액입니다. 현재 받을 돈은 remainingAmount입니다.
 * paymentDueDate는 청구서에 저장하지 않고 거래의 입금 예정일을 담습니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoiceResponse(
        String invoiceId,
        String invoiceNumber,
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        Long invoiceAmount,
        List<InvoiceAdjustmentResponse> adjustments,
        LocalDate paymentDueDate,
        String customerNote,
        OffsetDateTime sendRequestedAt,
        Long receivedAmountAtIssue,
        LocalDate issuedDate,
        String estimateNumber,
        Long receivedAmount,
        Long remainingAmount,
        List<InvoicePayment> payments
) {

    public static InvoiceResponse of(Invoice invoice, Deal deal, Estimate estimate, List<Payment> payments, ZoneId zone) {
        Money receivedAmount = Money.sum(payments.stream().map(Payment::getAmount).toList());
        Money remainingAmount = invoice.getTotalAmount().minus(receivedAmount).max(Money.ZERO);
        OffsetDateTime sendRequestedAt = invoice.getSendRequestedAt().atZone(zone).toOffsetDateTime();
        return new InvoiceResponse(
                invoice.getInvoiceId().toString(),
                invoice.getInvoiceNumber(),
                invoice.getSupplyAmount().amount(),
                invoice.getVatAmount().amount(),
                invoice.getTotalAmount().amount(),
                invoice.getBillingAmount().amount(),
                invoice.getAdjustments().stream().map(InvoiceAdjustmentResponse::from).toList(),
                deal.getPaymentDueDate(),
                invoice.getMessage(),
                sendRequestedAt,
                invoice.getPaidAmountAtIssue().amount(),
                sendRequestedAt.toLocalDate(),
                estimate.getEstimateNumber(),
                receivedAmount.amount(),
                remainingAmount.amount(),
                payments.stream().map(InvoicePayment::from).toList());
    }
}
