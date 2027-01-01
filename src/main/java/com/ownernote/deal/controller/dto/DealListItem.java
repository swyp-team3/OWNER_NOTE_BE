package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealListRow;

import java.time.LocalDate;

/**
 * 생략 가능한 필드: statusDate, customerName
 * statusDate는 거래 카드에 표시할 현재 단계의 날짜입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DealListItem(
        String dealId,
        String name,
        DealStatus status,
        LocalDate statusDate,
        String customerName,
        Long totalAmount
) {

    public static DealListItem from(DealListRow row) {
        return new DealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getStatus(),
                null,
                row.getCustomerName(),
                row.getTotalAmount().amount());
    }
}
