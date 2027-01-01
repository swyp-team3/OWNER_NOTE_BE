package com.ownernote.estimate.controller.dto;

import java.time.OffsetDateTime;

public record EstimateViewResponse(
        String estimateId,
        OffsetDateTime viewedAt
) {
}
