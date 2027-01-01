package com.ownernote.payment.controller.dto;

import java.time.LocalDate;

public record PaymentResponse(
        String paymentId,
        Long amount,
        LocalDate paidDate,
        PaymentMethod paymentMethod
) {
}
