package com.ownernote.member.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_member_social_identity",
        columnNames = {"oauth_provider", "social_user_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OAuthProvider oauthProvider;

    @Column(nullable = false)
    private String socialUserId;

    private String email;

    @Column(length = 50)
    private String name;

    @Column(nullable = false)
    private boolean estimateNotificationsEnabled;

    @Column(nullable = false)
    private boolean paymentNotificationsEnabled;

    public static Member create(OAuthProvider oauthProvider, String socialUserId, String email, String name) {
        Member member = new Member();
        member.oauthProvider = oauthProvider;
        member.socialUserId = socialUserId;
        member.email = email;
        member.name = name;
        member.estimateNotificationsEnabled = true;
        member.paymentNotificationsEnabled = true;
        return member;
    }
}
