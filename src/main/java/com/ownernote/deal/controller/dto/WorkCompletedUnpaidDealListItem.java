package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;

import java.time.LocalDate;

/**
 * 작업 완료 목록의 거래 카드입니다.
 * 생략 가능한 필드: customerName, paymentDueDate, dDay
 * paymentDueDateUndecided가 true이면 paymentDueDate와 dDay를 생략합니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkCompletedUnpaidDealListItem(
        String dealId,
        String name,
        String customerName,
        DealStatus status,
        Long remainingAmount,
        LocalDate paymentDueDate,
        Integer dDay,
        Boolean paymentDueDateUndecided
) {
}
