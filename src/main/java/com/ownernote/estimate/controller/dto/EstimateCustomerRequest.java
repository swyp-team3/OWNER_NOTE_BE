package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.customer.controller.dto.CustomerType;
import com.ownernote.global.validation.NullOrNotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 생략 가능한 필드: name, companyName, registrationNumber, phone, customerId
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateCustomerRequest(
        @NullOrNotBlank @Size(max = 100) String name,
        @NotNull CustomerType customerType,
        @NullOrNotBlank @Size(max = 100) String companyName,
        @NullOrNotBlank @Size(max = 12) String registrationNumber,
        @NullOrNotBlank @Size(max = 20) String phone,
        @Pattern(regexp = "\\S+") String customerId
) {
}
