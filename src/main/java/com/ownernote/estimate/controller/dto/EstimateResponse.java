package com.ownernote.estimate.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import com.ownernote.estimate.domain.DepositType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 생략 가능한 필드: acceptedBy, acceptedAt, workAddress, workScheduledDate, paymentDueDate, customerNote, firstViewedAt
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateResponse(
        String dealId,
        String estimateId,
        EstimateStatus status,
        AcceptedBy acceptedBy,
        OffsetDateTime acceptedAt,
        String estimateNumber,
        String title,
        String workAddress,
        LocalDate workScheduledDate,
        List<EstimateItemResponse> items,
        DepositType depositType,
        Long depositAmount,
        LocalDate paymentDueDate,
        String customerNote,
        Long supplyAmount,
        Long vatAmount,
        Long totalAmount,
        SupplierSnapshot supplier,
        EstimateCustomerResponse customer,
        OffsetDateTime firstViewedAt,
        LocalDate issuedDate,
        LocalDate validUntil,
        Boolean isRevised
) {
}
