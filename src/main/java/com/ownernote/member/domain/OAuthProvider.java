package com.ownernote.member.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OAuthProvider {
    KAKAO("카카오"),
    APPLE("애플");

    private final String displayName;
}
