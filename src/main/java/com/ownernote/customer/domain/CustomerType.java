package com.ownernote.customer.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CustomerType {
    INDIVIDUAL("개인"),
    BUSINESS("사업자");

    private final String displayName;
}
