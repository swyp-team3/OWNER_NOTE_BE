package com.ownernote.invoice.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AdjustmentType {
    ADDITION("추가", 1),
    DEDUCTION("차감", -1);

    private final String displayName;
    private final int sign;
}
