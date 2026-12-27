package com.ownernote.estimate.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

@Getter
@RequiredArgsConstructor
public enum DepositType {
    NONE("없음", BigDecimal.ZERO),
    PERCENT_30("계약금 30%", new BigDecimal("0.3")),
    PERCENT_50("계약금 50%", new BigDecimal("0.5")),
    FULL("전액", BigDecimal.ONE),
    CUSTOM("직접 입력", null);

    private final String displayName;
    private final BigDecimal ratio;
}
