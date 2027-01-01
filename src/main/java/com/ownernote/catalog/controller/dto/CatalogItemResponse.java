package com.ownernote.catalog.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 생략 가능한 필드: unit
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CatalogItemResponse(
        String catalogItemId,
        String name,
        Long defaultPrice,
        String unit
) {
}
