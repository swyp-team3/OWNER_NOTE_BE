package com.ownernote.invoice.controller.dto;

import com.ownernote.payment.domain.Payment;

import java.time.LocalDate;

public record InvoicePayment(
        LocalDate paidDate,
        Long amount
) {

    public static InvoicePayment from(Payment payment) {
        return new InvoicePayment(payment.getPaidDate(), payment.getAmount().amount());
    }
}
