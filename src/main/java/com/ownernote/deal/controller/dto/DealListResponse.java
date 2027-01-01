package com.ownernote.deal.controller.dto;

import java.util.List;

public record DealListResponse(
        List<DealListItem> items,
        Integer page,
        Integer size,
        Integer totalCount
) {
}
