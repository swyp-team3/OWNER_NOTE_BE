package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;

/**
 * 견적 확정 목록의 거래 카드입니다.
 * 생략 가능한 필드: customerName, workScheduledAt
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EstimateConfirmedDealListItem(
        String dealId,
        String name,
        String customerName,
        OffsetDateTime workScheduledAt
) {
}
