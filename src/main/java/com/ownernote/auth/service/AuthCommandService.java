package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.AppleChallenge;
import com.ownernote.auth.controller.dto.AppleFullName;
import com.ownernote.auth.controller.dto.AppleLoginRequest;
import com.ownernote.auth.controller.dto.SessionTokens;
import com.ownernote.auth.controller.dto.SocialLoginResult;
import com.ownernote.auth.domain.AppleLoginChallenge;
import com.ownernote.auth.domain.AuthSession;
import com.ownernote.auth.domain.UsedRefreshToken;
import com.ownernote.auth.repository.AppleLoginChallengeRepository;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.auth.repository.AuthSessionRepository.SessionId;
import com.ownernote.auth.repository.UsedRefreshTokenRepository;
import com.ownernote.auth.service.AppleClient.AppleIdentity;
import com.ownernote.auth.service.KakaoClient.KakaoUser;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static com.ownernote.auth.service.SessionTokenService.hash;
import static com.ownernote.member.controller.dto.Member.from;

@Service
@RequiredArgsConstructor
public class AuthCommandService {

    private static final int APPLE_CHALLENGE_EXPIRES_IN = 300;

    private final MemberRepository members;
    private final SessionTokenService tokens;
    private final KakaoClient kakao;
    private final AppleClient apple;
    private final AppleLoginChallengeRepository challenges;
    private final AuthSessionRepository sessions;
    private final UsedRefreshTokenRepository usedTokens;
    private final AuthQueryService queries;
    private final TransactionTemplate transaction;

    public SocialLoginResult loginWithKakao(String accessToken) {
        KakaoUser user = kakao.verify(accessToken);
        return login(OAuthProvider.KAKAO, user.socialUserId(), user.email(), user.name());
    }

    public AppleChallenge startAppleLogin() {
        apple.requireConfiguration();
        AppleLoginChallenge challenge = AppleLoginChallenge.create(UUID.randomUUID().toString(),
                UUID.randomUUID().toString(), Instant.now().plusSeconds(APPLE_CHALLENGE_EXPIRES_IN));
        return AppleChallenge.of(challenges.save(challenge), APPLE_CHALLENGE_EXPIRES_IN);
    }

    public SocialLoginResult loginWithApple(AppleLoginRequest request) {
        apple.requireConfiguration();
        queries.requireAvailableAppleChallenge(request.challengeId());
        AppleIdentity identity = apple.verifyIdentity(request.identityToken());
        consumeAppleChallenge(request.challengeId(), identity.nonce());
        apple.verifyCode(request.authorizationCode(), identity);
        return login(OAuthProvider.APPLE, identity.subject(), identity.email(), displayName(request.fullName()));
    }

    public SessionTokens refresh(String refreshToken) {
        String refreshTokenHash = hash(refreshToken);
        SessionTokens result = transaction.execute(status -> lockSession(refreshTokenHash)
                .map(session -> refreshSession(session, refreshTokenHash))
                .orElse(null));
        if (result == null) {
            throw new AuthException(AuthError.REFRESH_TOKEN_INVALID);
        }
        return result;
    }

    @Transactional
    public void logout(String refreshToken) {
        String refreshTokenHash = hash(refreshToken);
        sessions.findByRefreshTokenHash(refreshTokenHash)
                .map(SessionId::getAuthSessionId)
                .flatMap(sessions::findByAuthSessionId)
                .filter(session -> session.hasRefreshToken(refreshTokenHash))
                .ifPresent(session -> {
                    MDC.put("memberId", session.getMemberId().toString());
                    session.end(Instant.now());
                });
    }

    private Optional<AuthSession> lockSession(String refreshTokenHash) {
        return sessions.findByRefreshTokenHash(refreshTokenHash)
                .map(SessionId::getAuthSessionId)
                .or(() -> usedTokens.findByRefreshTokenHash(refreshTokenHash).map(UsedRefreshToken::getAuthSessionId))
                .flatMap(sessions::findByAuthSessionId);
    }

    private SessionTokens refreshSession(AuthSession session, String refreshTokenHash) {
        Instant now = Instant.now();
        if (!session.isActiveAt(now) || !members.existsById(session.getMemberId())) {
            return null;
        }
        MDC.put("memberId", session.getMemberId().toString());
        if (!session.hasRefreshToken(refreshTokenHash)) {
            session.end(now);
            return null;
        }
        return tokens.rotate(session, now);
    }

    private void consumeAppleChallenge(String challengeId, String nonce) {
        // 제공자와 코드를 교환하기 전에 로그인 시도의 사용을 확정한다.
        transaction.executeWithoutResult(status -> {
            AppleLoginChallenge challenge = challenges.findByChallengeId(challengeId)
                    .orElseThrow(() -> new AuthException(AuthError.APPLE_CHALLENGE_INVALID));
            if (!challenge.consume(nonce, Instant.now())) {
                throw new AuthException(AuthError.APPLE_CHALLENGE_INVALID);
            }
        });
    }

    private SocialLoginResult login(OAuthProvider provider, String socialUserId, String email, String name) {
        try {
            return transaction.execute(status -> members.findByOauthProviderAndSocialUserId(provider, socialUserId)
                    .map(member -> login(member, false))
                    .orElseGet(() -> register(provider, socialUserId, email, name)));
        } catch (DuplicateSocialMember exception) {
            // 동시에 가입한 요청이 먼저 저장한 회원을 새 트랜잭션에서 조회한다.
            return transaction.execute(status -> members.findByOauthProviderAndSocialUserId(provider, socialUserId)
                    .map(member -> login(member, false))
                    .orElseThrow(() -> exception.failure));
        }
    }

    private SocialLoginResult register(OAuthProvider provider, String socialUserId, String email, String name) {
        Member member = Member.create(provider, socialUserId, email, name);
        try {
            members.saveAndFlush(member);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateSocialMember(exception);
        }
        return login(member, true);
    }

    private SocialLoginResult login(Member member, boolean isNewMember) {
        MDC.put("memberId", member.getMemberId().toString());
        SessionTokens session = tokens.issue(member.getMemberId());
        return SocialLoginResult.of(from(member), isNewMember, session);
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

    private static final class DuplicateSocialMember extends RuntimeException {

        private final DataIntegrityViolationException failure;

        private DuplicateSocialMember(DataIntegrityViolationException failure) {
            super(failure);
            this.failure = failure;
        }
    }
}
