package com.ownernote.payment.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.invoice.controller.dto.InvoiceAction;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 생략 가능한 필드: statusChangedAt, workScheduledAt, paymentDueDate, customerName, invoiceAction
 * statusChangedAt은 거래가 현재 상태로 바뀐 시각입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SettlementListItem(
        String dealId,
        String name,
        DealStatus status,
        OffsetDateTime statusChangedAt,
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
