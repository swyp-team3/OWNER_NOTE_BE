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
}
