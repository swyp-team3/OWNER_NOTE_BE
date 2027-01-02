package com.ownernote.member.controller.dto;

/**
 * 키를 포함하고 값이 없을 때 null로 보내는 필드: displayName, email
 */
public record Member(
        String memberId,
        SocialProvider provider,
        String displayName,
        String email
) {
    public static Member from(com.ownernote.member.domain.Member member) {
        return new Member(member.getMemberId().toString(), SocialProvider.valueOf(member.getOauthProvider().name()),
                member.getName(), member.getEmail());
    }
}
