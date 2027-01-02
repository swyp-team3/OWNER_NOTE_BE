package com.ownernote.deal.controller.dto;

import com.ownernote.deal.domain.Deal;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record WorkScheduleResponse(
        String dealId,
        OffsetDateTime workScheduledAt
) {

    public static WorkScheduleResponse from(Deal deal, ZoneId zone) {
        return new WorkScheduleResponse(
                deal.getDealId().toString(),
                deal.getScheduledAt().atZone(zone).toOffsetDateTime());
    }
}
