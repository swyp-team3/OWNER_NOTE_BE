package com.ownernote.customer.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 생략 가능한 필드: companyName, registrationNumber, phone, defaultAddress
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerResponse(
        String customerId,
        String name,
        CustomerType customerType,
        String companyName,
        String registrationNumber,
        String phone,
        String defaultAddress
) {
}
