package com.ownernote.deal.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ownernote.deal.repository.ScheduledDealRow;

import java.time.LocalDate;

/**
 * 작업 중 목록의 거래 카드입니다.
 * 생략 가능한 필드: customerName, workScheduledDate
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record WorkInProgressDealListItem(
        String dealId,
        String name,
        String customerName,
        LocalDate workScheduledDate
) {

    public static WorkInProgressDealListItem of(ScheduledDealRow row) {
        return new WorkInProgressDealListItem(
                row.getDealId().toString(),
                row.getName(),
                row.getCustomerName(),
                row.getScheduledDate());
    }
}
