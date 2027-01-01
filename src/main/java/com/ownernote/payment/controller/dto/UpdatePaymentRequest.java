package com.ownernote.payment.controller.dto;

import java.time.LocalDate;

public record UpdatePaymentRequest(
        Long amount,
        LocalDate paidDate,
        PaymentMethod paymentMethod
) {
}
