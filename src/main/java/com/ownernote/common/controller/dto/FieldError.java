package com.ownernote.common.controller.dto;

public record FieldError(
        String field,
        FieldErrorCode code
) {
}
