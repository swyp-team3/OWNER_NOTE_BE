package com.ownernote.estimate.controller.dto;

import com.ownernote.estimate.domain.SendChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResendEstimateRequest(
        @NotNull @Pattern(regexp = "\\S+") String estimateId,
        @NotNull SendChannel channel,
        @NotBlank @Size(max = 200) String message
) {
}
