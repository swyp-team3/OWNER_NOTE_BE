package com.ownernote.payment.controller.dto;

import java.util.List;

public record SettlementListResponse(
        List<SettlementListItem> items,
        Integer page,
        Integer size,
        Integer totalCount,
        Long totalRemainingAmount,
        Long monthlyReceivedAmount,
        SettlementDueCounts dueCounts,
        Integer monthlyCompletedDealCount
) {
}
