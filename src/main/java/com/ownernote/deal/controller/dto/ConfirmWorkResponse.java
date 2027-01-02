package com.ownernote.deal.controller.dto;

import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record ConfirmWorkResponse(
        String dealId,
        DealStatus status,
        OffsetDateTime workConfirmedAt
) {

    public static ConfirmWorkResponse from(Deal deal, ZoneId zone) {
        return new ConfirmWorkResponse(
                deal.getDealId().toString(),
                deal.getStatus(),
                deal.getConfirmedAt().atZone(zone).toOffsetDateTime());
    }
}
