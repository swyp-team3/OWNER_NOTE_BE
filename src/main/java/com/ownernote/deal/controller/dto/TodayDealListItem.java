package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.ScheduledDealRow;
import com.ownernote.deal.repository.WorkCompletedUnpaidDealRow;
import com.ownernote.global.domain.Money;

import java.time.LocalDate;

/**
 * 오늘 처리할 거래 카드입니다.
 * 생략 가능한 필드: customerName, remainingAmount, paymentDueDate, workScheduledDate
 * remainingAmount와 paymentDueDate는 입금 카드(PAYMENT_DUE_TODAY)에만,
 * workScheduledDate는 작업 카드(WORK_SCHEDULED_TODAY)에만 담고 다른 카드에서는 생략합니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TodayDealListItem(
        String dealId,
        String name,
        String customerName,
        DealStatus status,
        TodayDealType type,
        Long remainingAmount,
        LocalDate paymentDueDate,
        LocalDate workScheduledDate
) {

    public static TodayDealListItem of(WorkCompletedUnpaidDealRow row, Money remainingAmount) {
        return new TodayDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                row.getStatus(),
                TodayDealType.PAYMENT_DUE_TODAY,
                remainingAmount.amount(),
                row.getPaymentDueDate(),
                null);
    }

    public static TodayDealListItem of(ScheduledDealRow row) {
        return new TodayDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                DealStatus.WORK_IN_PROGRESS,
                TodayDealType.WORK_SCHEDULED_TODAY,
                null,
                null,
                row.getScheduledDate());
    }
}
