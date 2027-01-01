package com.ownernote.estimate.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SendChannel {
    KAKAO("카카오톡"),
    SMS("문자");

    private final String displayName;
}
