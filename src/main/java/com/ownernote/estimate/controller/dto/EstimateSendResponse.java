package com.ownernote.estimate.controller.dto;

import com.ownernote.deal.domain.Deal;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateSendHistory;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record EstimateSendResponse(
        String dealId,
        String estimateId,
        String shareUrl,
        OffsetDateTime sendRequestedAt
) {

    public static EstimateSendResponse of(
            Deal deal,
            Estimate estimate,
            EstimateSendHistory sendHistory,
            String shareUrl,
            ZoneId zone
    ) {
        return new EstimateSendResponse(
                deal.getDealId().toString(),
                estimate.getEstimateId().toString(),
                shareUrl,
                sendHistory.getSendRequestedAt().atZone(zone).toOffsetDateTime());
    }
}
