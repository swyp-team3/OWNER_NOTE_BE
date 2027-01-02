package com.ownernote.member.controller;

import com.ownernote.auth.controller.AccessTokenFilter;
import com.ownernote.auth.service.AuthError;
import com.ownernote.auth.service.AuthException;
import com.ownernote.member.controller.dto.Member;
import com.ownernote.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("!local")
@RequiredArgsConstructor
public class MemberController {

    private final MemberRepository members;

    @GetMapping("/api/v1/members/me")
    public ResponseEntity<Member> getMyMember(@RequestAttribute(AccessTokenFilter.MEMBER_ID) Long memberId) {
        Member member = members.findById(memberId)
                .map(Member::from)
                .orElseThrow(() -> new AuthException(AuthError.UNAUTHENTICATED));
        return ResponseEntity.ok().body(member);
    }
}
