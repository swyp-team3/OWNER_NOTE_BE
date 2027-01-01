package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.invoice.controller.dto.InvoiceAction;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 생략 가능한 필드: stageDate, workScheduledAt, paymentDueDate, customerName, invoiceAction
 * stageDate는 거래 카드에 표시할 현재 단계의 날짜입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DealListItem(
        String dealId,
        String name,
        DealStage stage,
        LocalDate stageDate,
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
