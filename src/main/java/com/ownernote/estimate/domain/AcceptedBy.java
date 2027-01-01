package com.ownernote.estimate.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AcceptedBy {
    OWNER("사업주"),
    CUSTOMER("고객");

    private final String displayName;
}
