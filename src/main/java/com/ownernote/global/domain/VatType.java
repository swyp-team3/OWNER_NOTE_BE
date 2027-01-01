package com.ownernote.global.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum VatType {
    EXCLUSIVE("부가세 별도"),
    INCLUSIVE("부가세 포함"),
    NOT_APPLICABLE("부가세 해당 없음");

    private final String displayName;
}
