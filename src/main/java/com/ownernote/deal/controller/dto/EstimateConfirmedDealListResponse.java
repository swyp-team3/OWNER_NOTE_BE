package com.ownernote.deal.controller.dto;

import java.util.List;

public record EstimateConfirmedDealListResponse(
        List<EstimateConfirmedDealListItem> items,
        Integer totalCount
) {

    public static EstimateConfirmedDealListResponse of(List<EstimateConfirmedDealListItem> items) {
        return new EstimateConfirmedDealListResponse(items, items.size());
    }
}
