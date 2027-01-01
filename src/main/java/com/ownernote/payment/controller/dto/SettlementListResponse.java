package com.ownernote.payment.controller.dto;

import com.ownernote.deal.controller.dto.DealListItem;

import java.util.List;

public record SettlementListResponse(
        List<DealListItem> items,
        Integer page,
        Integer size,
        Integer totalCount,
        Long totalRemainingAmount,
        Long monthlyReceivedAmount,
        SettlementDueCounts dueCounts,
        Integer monthlyCompletedDealCount
) {
}
