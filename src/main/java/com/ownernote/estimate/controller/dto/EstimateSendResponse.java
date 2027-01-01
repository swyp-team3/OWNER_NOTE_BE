package com.ownernote.estimate.controller.dto;

import java.time.OffsetDateTime;

public record EstimateSendResponse(
        String dealId,
        String estimateId,
        String shareUrl,
        OffsetDateTime sendRequestedAt
) {
}
