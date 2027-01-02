package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;

import java.time.OffsetDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CompleteWorkResponse(
        String dealId,
        DealStatus status,
        OffsetDateTime workConfirmedAt,
        OffsetDateTime workCompletedAt,
        Long receivedAmount,
        Long remainingAmount
) {
}
