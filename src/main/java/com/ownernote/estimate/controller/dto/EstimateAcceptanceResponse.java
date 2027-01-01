package com.ownernote.estimate.controller.dto;

import java.time.OffsetDateTime;

public record EstimateAcceptanceResponse(
        String estimateId,
        AcceptedBy acceptedBy,
        OffsetDateTime acceptedAt
) {
}
