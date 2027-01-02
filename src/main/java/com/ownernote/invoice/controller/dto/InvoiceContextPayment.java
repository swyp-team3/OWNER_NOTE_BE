package com.ownernote.invoice.controller.dto;

import com.ownernote.payment.controller.dto.PaymentMethod;

import java.time.LocalDate;

public record InvoiceContextPayment(
        String paymentId,
        LocalDate paidDate,
        Long amount,
        PaymentMethod paymentMethod,
        Long depositCoveredAmount
) {
}
