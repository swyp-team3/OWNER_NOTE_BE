package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.WorkCompletedUnpaidDealRow;
import com.ownernote.global.domain.Money;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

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

    public static WorkCompletedUnpaidDealListItem of(WorkCompletedUnpaidDealRow row, Money remainingAmount, LocalDate today) {
        boolean undecided = row.getStatus() == DealStatus.WORK_COMPLETED || row.getPaymentDueDate() == null;

        return new WorkCompletedUnpaidDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                row.getStatus(),
                remainingAmount.amount(),
                undecided ? null : row.getPaymentDueDate(),
                undecided ? null : (int) ChronoUnit.DAYS.between(today, row.getPaymentDueDate()),
                undecided);
    }
}
