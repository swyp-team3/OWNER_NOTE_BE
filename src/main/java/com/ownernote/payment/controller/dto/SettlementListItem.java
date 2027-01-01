package com.ownernote.payment.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.invoice.controller.dto.InvoiceAction;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 생략 가능한 필드: statusDate, workScheduledAt, paymentDueDate, customerName, invoiceAction
 * statusDate는 거래 카드에 표시할 현재 단계의 날짜입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SettlementListItem(
        String dealId,
        String name,
        DealStatus status,
        LocalDate statusDate,
        OffsetDateTime workScheduledAt,
        LocalDate paymentDueDate,
        Long receivedAmount,
        Long remainingAmount,
        String customerName,
        Long totalAmount,
        OffsetDateTime updatedAt,
        InvoiceAction invoiceAction,
        Integer viewCount
) {
}
