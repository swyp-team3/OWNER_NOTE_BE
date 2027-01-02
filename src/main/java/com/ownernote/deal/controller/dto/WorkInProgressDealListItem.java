package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.repository.ScheduledDealRow;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 작업 중 목록의 거래 카드입니다.
 * 생략 가능한 필드: customerName, workScheduledAt
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkInProgressDealListItem(
        String dealId,
        String name,
        String customerName,
        OffsetDateTime workScheduledAt
) {

    public static WorkInProgressDealListItem of(ScheduledDealRow row, ZoneId zone) {
        return new WorkInProgressDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                row.getScheduledAt() == null ? null : row.getScheduledAt().atZone(zone).toOffsetDateTime());
    }
}
