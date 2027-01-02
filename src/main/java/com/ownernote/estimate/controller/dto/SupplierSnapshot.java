package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 생략 가능한 필드: registrationNumber, businessType, businessItem
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SupplierSnapshot(
        @NotBlank @Size(max = 100) String displayName,
        @NotBlank @Size(max = 20) String phone,
        @NotBlank String bank,
        @NotBlank @Size(max = 50) String accountNumber,
        @NotBlank @Size(max = 100) String accountHolder,
        @NullOrNotBlank @Size(max = 12) String registrationNumber,
        @NotBlank @Size(max = 100) String representativeName,
        @NotBlank @Size(max = 255) String address,
        @NullOrNotBlank @Size(max = 100) String businessType,
        @NullOrNotBlank @Size(max = 100) String businessItem
) {
}
