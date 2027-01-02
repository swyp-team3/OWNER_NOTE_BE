package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.global.domain.Money;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CompleteWorkResponse(
        String dealId,
        DealStatus status,
        OffsetDateTime workConfirmedAt,
        OffsetDateTime workCompletedAt,
        Long receivedAmount,
        Long remainingAmount
) {

    public static CompleteWorkResponse of(Deal deal, Money receivedAmount, Money remainingAmount, ZoneId zone) {
        return new CompleteWorkResponse(
                deal.getDealId().toString(),
                deal.getStatus(),
                deal.getConfirmedAt().atZone(zone).toOffsetDateTime(),
                deal.getCompletedAt().atZone(zone).toOffsetDateTime(),
                receivedAmount.amount(),
                remainingAmount.amount());
    }
}
