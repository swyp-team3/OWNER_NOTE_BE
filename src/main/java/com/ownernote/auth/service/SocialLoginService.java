package com.ownernote.auth.service;

import com.ownernote.auth.controller.dto.SessionTokens;
import com.ownernote.auth.controller.dto.SocialLoginResult;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import static com.ownernote.member.controller.dto.Member.from;

@Service
@RequiredArgsConstructor
public class SocialLoginService {

    private final MemberRepository members;
    private final SessionTokenService tokens;
    private final TransactionTemplate transaction;

    public SocialLoginResult login(OAuthProvider provider, String socialUserId, String email, String name) {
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

    private static final class DuplicateSocialMember extends RuntimeException {

        private final DataIntegrityViolationException failure;

        private DuplicateSocialMember(DataIntegrityViolationException failure) {
            super(failure);
            this.failure = failure;
        }
    }
}
