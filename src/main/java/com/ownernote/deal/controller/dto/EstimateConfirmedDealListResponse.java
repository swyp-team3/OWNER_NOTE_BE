package com.ownernote.deal.controller.dto;

import java.util.List;

public record EstimateConfirmedDealListResponse(
        List<EstimateConfirmedDealListItem> items,
        Integer totalCount
) {
}
