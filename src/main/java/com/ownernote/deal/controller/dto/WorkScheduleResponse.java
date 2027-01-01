package com.ownernote.deal.controller.dto;

import java.time.OffsetDateTime;

public record WorkScheduleResponse(
        String dealId,
        String estimateId,
        OffsetDateTime workScheduledAt
) {
}
