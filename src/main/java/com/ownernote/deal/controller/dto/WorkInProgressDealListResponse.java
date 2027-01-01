package com.ownernote.deal.controller.dto;

import java.util.List;

public record WorkInProgressDealListResponse(
        List<WorkInProgressDealListItem> items,
        Integer totalCount
) {

    public static WorkInProgressDealListResponse of(List<WorkInProgressDealListItem> items) {
        return new WorkInProgressDealListResponse(items, items.size());
    }
}
