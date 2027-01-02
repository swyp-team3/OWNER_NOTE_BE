package com.ownernote.invoice.controller.dto;

import com.ownernote.global.domain.Money;
import com.ownernote.payment.controller.dto.PaymentMethod;
import com.ownernote.payment.domain.Payment;

import java.time.LocalDate;

public record InvoiceContextPayment(
        String paymentId,
        LocalDate paidDate,
        Long amount,
        PaymentMethod paymentMethod,
        Long depositCoveredAmount
) {

    public static InvoiceContextPayment of(Payment payment, Money depositCoveredAmount) {
        return new InvoiceContextPayment(
                payment.getPaymentId().toString(),
                payment.getPaidDate(),
                payment.getAmount().amount(),
                PaymentMethod.valueOf(payment.getMethod().name()),
                depositCoveredAmount.amount());
    }
}
