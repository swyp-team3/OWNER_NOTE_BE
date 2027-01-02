package com.ownernote.deal.controller.dto;

import java.util.List;

public record TodayDealListResponse(
        List<TodayDealListItem> items,
        Integer totalCount
) {

    public static TodayDealListResponse of(List<TodayDealListItem> items) {
        return new TodayDealListResponse(items, items.size());
    }
}
