package com.ownernote.invoice.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AdjustmentType {
    ADDITION("추가"),
    DEDUCTION("차감");

    private final String displayName;
}
