package com.ownernote.business.controller.dto;

import com.ownernote.global.domain.VatType;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 생략 가능한 필드: registrationNumber
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BusinessResponse(
        String businessId,
        String displayName,
        String phone,
        String bank,
        String accountNumber,
        String accountHolder,
        String registrationNumber,
        String representativeName,
        String address,
        String businessType,
        String businessItem,
        VatType defaultVatType
) {
}
