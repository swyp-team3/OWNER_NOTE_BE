package com.ownernote.deal.controller.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ChangeWorkScheduleRequest(@NotNull LocalDate workScheduledDate) {
}
