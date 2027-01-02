package com.ownernote.deal.controller.dto;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record ChangeWorkScheduleRequest(@NotNull OffsetDateTime workScheduledAt) {
}
