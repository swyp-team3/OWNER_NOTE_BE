package com.ownernote.deal.controller.dto;

import java.util.List;

public record WorkCompletedUnpaidDealListResponse(
        List<WorkCompletedUnpaidDealListItem> items,
        Integer totalCount
) {
}
