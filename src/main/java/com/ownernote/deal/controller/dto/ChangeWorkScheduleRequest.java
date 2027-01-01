package com.ownernote.deal.controller.dto;

import java.time.OffsetDateTime;

public record ChangeWorkScheduleRequest(OffsetDateTime workScheduledAt) {
}
