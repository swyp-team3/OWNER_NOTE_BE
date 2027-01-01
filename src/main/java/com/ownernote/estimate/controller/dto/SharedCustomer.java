package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.customer.controller.dto.CustomerType;

/**
 * 생략 가능한 필드: name, companyName, registrationNumber
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SharedCustomer(
        String name,
        CustomerType customerType,
        String companyName,
        String registrationNumber
) {
}
