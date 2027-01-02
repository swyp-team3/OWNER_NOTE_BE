package com.ownernote.auth.controller.dto;

import com.ownernote.member.controller.dto.Member;

public record SocialLoginResult(
        Boolean isNewMember,
        Member member,
        String tokenType,
        String accessToken,
        Integer accessTokenExpiresIn,
        String refreshToken,
        Integer refreshTokenExpiresIn
) {
    public static SocialLoginResult of(Member member, boolean isNewMember, SessionTokens tokens) {
        return new SocialLoginResult(isNewMember, member, tokens.tokenType(), tokens.accessToken(),
                tokens.accessTokenExpiresIn(), tokens.refreshToken(), tokens.refreshTokenExpiresIn());
    }
}
