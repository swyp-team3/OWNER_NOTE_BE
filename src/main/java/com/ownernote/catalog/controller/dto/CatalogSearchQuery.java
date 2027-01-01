package com.ownernote.catalog.controller.dto;

/**
 * 생략 가능한 필드: query, page, size
 */
public record CatalogSearchQuery(
        String query,
        Integer page,
        Integer size
) {
}
