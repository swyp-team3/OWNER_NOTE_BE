package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.repository.ScheduledDealRow;

import java.time.DayOfWeek;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 견적 확정 목록의 거래 카드입니다.
 * 생략 가능한 필드: customerName, workScheduledAt, workScheduledDayOfWeek
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateConfirmedDealListItem(
        String dealId,
        String name,
        String customerName,
        OffsetDateTime workScheduledAt,
        DayOfWeek workScheduledDayOfWeek
) {

    public static EstimateConfirmedDealListItem of(ScheduledDealRow row, ZoneId zone) {
        OffsetDateTime workScheduledAt = row.getScheduledAt() == null
                ? null
                : row.getScheduledAt().atZone(zone).toOffsetDateTime();

        return new EstimateConfirmedDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                workScheduledAt,
                workScheduledAt == null ? null : workScheduledAt.getDayOfWeek());
    }
}
