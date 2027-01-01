package com.ownernote.deal.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum InvoiceAction {
    SENT("청구서 발송"),
    SKIPPED("청구 건너뛰기");

    private final String displayName;
}
