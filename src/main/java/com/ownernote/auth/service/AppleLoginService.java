package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.AppleChallenge;
import com.ownernote.auth.controller.dto.AppleFullName;
import com.ownernote.auth.controller.dto.AppleLoginRequest;
import com.ownernote.auth.controller.dto.SocialLoginResult;
import com.ownernote.auth.service.AppleClient.AppleIdentity;
import com.ownernote.member.domain.OAuthProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AppleLoginService {

    private final AppleChallengeService challenges;
    private final AppleClient apple;
    private final SocialLoginService socialLogin;

    public AppleChallenge start() {
        apple.requireConfiguration();
        return challenges.issue();
    }

    public SocialLoginResult login(AppleLoginRequest request) {
        apple.requireConfiguration();
        challenges.requireAvailable(request.challengeId());
        AppleIdentity identity = apple.verifyIdentity(request.identityToken());
        challenges.consume(request.challengeId(), identity.nonce());
        apple.verifyCode(request.authorizationCode(), identity);
        return socialLogin.login(OAuthProvider.APPLE, identity.subject(), identity.email(), displayName(request.fullName()));
    }

    private String displayName(AppleFullName fullName) {
        if (fullName == null) {
            return null;
        }
        String familyName = fullName.familyName() == null ? "" : fullName.familyName().strip();
        String givenName = fullName.givenName() == null ? "" : fullName.givenName().strip();
        String name = familyName + givenName;
        int maxLength = Math.min(50, name.codePointCount(0, name.length()));
        return name.substring(0, name.offsetByCodePoints(0, maxLength));
    }
}
