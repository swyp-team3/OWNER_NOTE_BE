package com.ownernote.auth.service;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.exception.BusinessException;
import lombok.Getter;

import java.util.List;

@Getter
public class AuthException extends BusinessException {

    private final String retryAfter;

    public AuthException(AuthError error) {
        this(error, List.of(), null);
    }

    public AuthException(AuthError error, List<FieldError> details) {
        this(error, details, null);
    }

    public AuthException(AuthError error, String retryAfter) {
        this(error, List.of(), retryAfter);
    }

    private AuthException(AuthError error, List<FieldError> details, String retryAfter) {
        super(error, List.copyOf(details));
        this.retryAfter = retryAfter;
    }
}
