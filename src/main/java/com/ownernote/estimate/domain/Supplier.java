package com.ownernote.estimate.domain;

import com.ownernote.business.domain.BankCode;
import com.ownernote.business.domain.Business;
import com.ownernote.business.exception.BusinessErrorCode;
import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;

import java.util.ArrayList;
import java.util.List;

/**
 * 견적서에 남기는 공급자 정보. 사업자등록번호, 업태, 종목은 없을 수 있다.
 */
public record Supplier(
        String name,
        String representativeName,
        String businessAddress,
        String phone,
        BankCode bank,
        String accountNumber,
        String accountHolder,
        String registrationNumber,
        String businessType,
        String businessCategory
) {

    /** 등록한 사업장 정보를 그대로 쓴다. 필수 정보가 비어 있으면 빠진 항목을 모두 알린다. */
    public static Supplier from(Business business) {
        List<FieldError> missingFields = new ArrayList<>();
        addIfMissing(missingFields, "displayName", business.getBusinessName());
        addIfMissing(missingFields, "representativeName", business.getRepresentativeName());
        addIfMissing(missingFields, "address", business.getBusinessAddress());
        addIfMissing(missingFields, "phone", business.getPhone());
        addIfMissing(missingFields, "bank", business.getBank() == null ? null : business.getBank().name());
        addIfMissing(missingFields, "accountNumber", business.getAccountNumber());
        addIfMissing(missingFields, "accountHolder", business.getAccountHolder());
        if (!missingFields.isEmpty()) {
            throw new BusinessException(BusinessErrorCode.BUSINESS_REQUIRED, missingFields);
        }

        return new Supplier(
                business.getBusinessName(),
                business.getRepresentativeName(),
                business.getBusinessAddress(),
                business.getPhone(),
                business.getBank(),
                business.getAccountNumber(),
                business.getAccountHolder(),
                business.getRegistrationNumber(),
                business.getBusinessType(),
                business.getBusinessCategory());
    }

    private static void addIfMissing(List<FieldError> missingFields, String field, String value) {
        if (value == null || value.isBlank()) {
            missingFields.add(new FieldError("supplier." + field, FieldErrorCode.REQUIRED));
        }
    }
}
