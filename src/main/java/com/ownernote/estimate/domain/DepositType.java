package com.ownernote.estimate.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DepositType {
    NONE("없음"),
    PERCENT_30("계약금 30%"),
    PERCENT_50("계약금 50%"),
    FULL("전액"),
    CUSTOM("직접 입력");

    private final String displayName;
}
