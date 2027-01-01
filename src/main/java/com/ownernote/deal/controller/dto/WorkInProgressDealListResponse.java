package com.ownernote.deal.controller.dto;

import java.util.List;

public record WorkInProgressDealListResponse(
        List<WorkInProgressDealListItem> items,
        Integer totalCount
) {
}
