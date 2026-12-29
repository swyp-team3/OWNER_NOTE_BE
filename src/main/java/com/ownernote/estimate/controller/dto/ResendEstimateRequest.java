package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 생략 가능한 필드: message
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResendEstimateRequest(
        @NotNull @Pattern(regexp = "\\S+") String estimateId,
        @NotNull SendChannel channel,
        @NullOrNotBlank @Size(max = 500) String message
) {
}
