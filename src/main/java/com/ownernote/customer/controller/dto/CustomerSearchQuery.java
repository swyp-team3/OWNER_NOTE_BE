package com.ownernote.customer.controller.dto;

/**
 * 생략 가능한 필드: query, page, size
 */
public record CustomerSearchQuery(
        String query,
        Integer page,
        Integer size
) {
}
