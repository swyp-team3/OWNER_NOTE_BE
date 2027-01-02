package com.ownernote.invoice.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.business.domain.Business;

/**
 * 사업장에 없는 값은 생략한다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvoicePreviewBusiness(
        String businessName,
        String representativeName,
        String registrationNumber,
        String businessAddress,
        String businessType,
        String businessCategory,
        String phone,
        String bank,
        String accountNumber,
        String accountHolder
) {

    public static InvoicePreviewBusiness from(Business business) {
        return new InvoicePreviewBusiness(
                business.getBusinessName(),
                business.getRepresentativeName(),
                business.getRegistrationNumber(),
                business.getBusinessAddress(),
                business.getBusinessType(),
                business.getBusinessCategory(),
                business.getPhone(),
                business.getBank() == null ? null : business.getBank().getDisplayName(),
                business.getAccountNumber(),
                business.getAccountHolder());
    }
}
