package com.ownernote.payment.controller.dto;

import java.time.LocalDate;

/**
 * 키를 포함하고 값이 없을 때 null로 보내는 필드: paymentDueDate
 */
public record PaymentDueDateResponse(
        String dealId,
        LocalDate paymentDueDate
) {
}
