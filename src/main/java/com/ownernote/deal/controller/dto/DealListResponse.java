package com.ownernote.deal.controller.dto;

import java.util.List;

public record DealListResponse(
        List<DealListItem> items,
        Integer totalCount
) {

    public static DealListResponse of(List<DealListItem> items) {
        return new DealListResponse(items, items.size());
    }
}
