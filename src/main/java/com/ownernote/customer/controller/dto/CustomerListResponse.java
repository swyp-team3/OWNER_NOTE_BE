package com.ownernote.customer.controller.dto;

import java.util.List;

public record CustomerListResponse(
        List<CustomerResponse> items,
        Integer page,
        Integer size,
        Integer totalCount
) {
}
