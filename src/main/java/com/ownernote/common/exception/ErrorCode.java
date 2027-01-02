package com.ownernote.common.exception;

import org.springframework.http.HttpStatus;

public interface ErrorCode {

    String code();

    HttpStatus status();

    String message();

    boolean retryable();
}
