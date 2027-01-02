package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.repository.ScheduledDealRow;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * 견적 확정 목록의 거래 카드입니다.
 * 생략 가능한 필드: customerName, workScheduledDate, workScheduledDayOfWeek
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateConfirmedDealListItem(
        String dealId,
        String name,
        String customerName,
        LocalDate workScheduledDate,
        DayOfWeek workScheduledDayOfWeek
) {

    public static EstimateConfirmedDealListItem of(ScheduledDealRow row) {
        LocalDate workScheduledDate = row.getScheduledDate();

        return new EstimateConfirmedDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                workScheduledDate,
                workScheduledDate == null ? null : workScheduledDate.getDayOfWeek());
    }
}
