package com.ownernote.payment.controller.dto;

import java.util.List;

public record PaymentListResponse(
        List<PaymentResponse> items,
        Long receivedAmount,
        Long remainingAmount
) {
}
