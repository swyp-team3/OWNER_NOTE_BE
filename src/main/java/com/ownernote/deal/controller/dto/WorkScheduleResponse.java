package com.ownernote.deal.controller.dto;

import com.ownernote.deal.domain.Deal;

import java.time.LocalDate;

public record WorkScheduleResponse(
        String dealId,
        LocalDate workScheduledDate
) {

    public static WorkScheduleResponse from(Deal deal) {
        return new WorkScheduleResponse(
                deal.getDealId().toString(),
                deal.getScheduledDate());
    }
}
