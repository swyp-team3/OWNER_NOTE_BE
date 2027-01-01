package com.ownernote.common.controller.dto;

import java.util.List;

public record ErrorDetail(
        String code,
        String message,
        String requestId,
        Boolean retryable,
        List<FieldError> details
) {
}
