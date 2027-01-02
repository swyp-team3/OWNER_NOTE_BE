package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealListRow;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * 생략 가능한 필드: customerName
 * statusChangedAt은 거래가 현재 상태로 바뀐 시각입니다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DealListItem(
        String dealId,
        String name,
        DealStatus status,
        OffsetDateTime statusChangedAt,
        String customerName,
        Long totalAmount
) {

    public static DealListItem from(DealListRow row, ZoneId zone) {
        return new DealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getStatus(),
                row.getStatusChangedAt().atZone(zone).toOffsetDateTime(),
                row.getCustomerName(),
                row.getTotalAmount().amount());
    }
}
