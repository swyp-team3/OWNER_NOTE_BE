package com.ownernote.invoice.controller.dto;

import java.time.LocalDate;

public record InvoicePayment(
        LocalDate paidDate,
        Long amount
) {
}
