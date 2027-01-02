package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.SocialLoginResult;
import com.ownernote.auth.service.KakaoClient.KakaoUser;
import com.ownernote.member.domain.OAuthProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KakaoLoginService {

    private final KakaoClient kakaoClient;
    private final SocialLoginService socialLogin;

    public SocialLoginResult login(String accessToken) {
        KakaoUser user = kakaoClient.verify(accessToken);
        return socialLogin.login(OAuthProvider.KAKAO, user.socialUserId(), user.email(), user.name());
    }
}
