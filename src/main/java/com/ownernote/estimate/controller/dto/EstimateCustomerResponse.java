package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.customer.controller.dto.CustomerType;

/**
 * 생략 가능한 필드: name, companyName, registrationNumber, phone, customerId
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateCustomerResponse(
        String name,
        CustomerType customerType,
        String companyName,
        String registrationNumber,
        String phone,
        String customerId
) {
}
