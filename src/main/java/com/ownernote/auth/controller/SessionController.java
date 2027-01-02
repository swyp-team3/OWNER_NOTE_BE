package com.ownernote.auth.controller;

import com.ownernote.auth.controller.dto.RefreshTokenRequest;
import com.ownernote.auth.controller.dto.SessionTokens;
import com.ownernote.auth.service.RefreshRateLimiter;
import com.ownernote.auth.service.SessionTokenService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class SessionController {

    private final SessionTokenService sessions;
    private final AuthRequestReader requests;
    private final RefreshRateLimiter refreshRateLimiter;

    @PostMapping(path = "/refresh", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SessionTokens> refresh(HttpServletRequest request) {
        refreshRateLimiter.check(request.getRemoteAddr());
        RefreshTokenRequest body = refreshToken(request);
        return ResponseEntity.ok().body(sessions.refresh(body.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        RefreshTokenRequest body = refreshToken(request);
        sessions.logout(body.refreshToken());
        return ResponseEntity.noContent().build();
    }

    private RefreshTokenRequest refreshToken(HttpServletRequest request) {
        return new RefreshTokenRequest(requests.readToken(request, "refreshToken", 512));
    }
}
