package com.ownernote.auth.controller;

import com.ownernote.auth.controller.dto.KakaoLoginRequest;
import com.ownernote.auth.controller.dto.SocialLoginResult;
import com.ownernote.auth.service.AuthCommandService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class KakaoLoginController {

    private final AuthCommandService commands;
    private final AuthRequestReader requests;

    @PostMapping(path = "/api/v1/auth/social/kakao", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SocialLoginResult> login(HttpServletRequest request) {
        KakaoLoginRequest body = new KakaoLoginRequest(requests.readToken(request, "accessToken", 4096));
        return ResponseEntity.ok().body(commands.loginWithKakao(body.accessToken()));
    }
}
