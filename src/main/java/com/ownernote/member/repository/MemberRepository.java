package com.ownernote.member.repository;

import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByOauthProviderAndSocialUserId(OAuthProvider oauthProvider, String socialUserId);
}