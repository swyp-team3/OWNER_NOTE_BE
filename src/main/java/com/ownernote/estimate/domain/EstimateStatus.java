package com.ownernote.estimate.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EstimateStatus {
    SENT("발송"),
    VIEWED("열람"),
    ACCEPTED("수락"),
    CANCELED("취소");

    private final String displayName;
}
