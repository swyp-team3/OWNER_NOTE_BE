package com.ownernote.catalog.controller.dto;

import java.util.List;

public record CatalogItemListResponse(
        List<CatalogItemResponse> items,
        Integer page,
        Integer size,
        Integer totalCount
) {
}
