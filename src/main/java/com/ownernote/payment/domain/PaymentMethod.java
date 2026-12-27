package com.ownernote.payment.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PaymentMethod {
    BANK_TRANSFER("계좌이체"),
    CASH("현금"),
    CARD("카드"),
    OTHER("기타");

    private final String displayName;
}
