package com.ownernote.estimate.controller.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 화면에서 확인한 견적서 ID를 보냅니다. 수정본이 저장되면 ID가 달라집니다.
 */
public record EstimateReferenceRequest(@NotNull @Pattern(regexp = "\\S+") String estimateId) {
}
