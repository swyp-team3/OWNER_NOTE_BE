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
 * 청구 전(WORK_COMPLETED) 또는 청구·입금 대기(PAYMENT_PENDING) 거래에 입금 예정일이 없으면
 * paymentDueDateUndecided가 true이며 paymentDueDate와 dDay를 생략합니다.
 * 청구 전이어도 입금 예정일이 있으면 그대로 내려줍니다.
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
        boolean undecided = row.getPaymentDueDate() == null;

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
