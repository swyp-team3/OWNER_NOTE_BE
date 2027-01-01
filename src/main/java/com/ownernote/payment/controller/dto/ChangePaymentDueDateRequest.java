package com.ownernote.payment.controller.dto;

import java.time.LocalDate;

/**
 * 키를 포함하고 값이 없을 때 null로 보내는 필드: paymentDueDate
 * 입금 예정일을 해제하려면 paymentDueDate에 null을 보냅니다.
 */
public record ChangePaymentDueDateRequest(LocalDate paymentDueDate) {
}
