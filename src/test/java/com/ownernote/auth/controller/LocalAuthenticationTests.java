package com.ownernote.auth.controller;

import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.profiles.active=local",
        "spring.datasource.url=jdbc:h2:mem:local-authentication"
})
@Transactional
class LocalAuthenticationTests {

    private static final String SUMMARY = "/api/v1/deals/summary";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MemberRepository members;
    @Autowired
    private SessionTokenService tokens;

    @Test
    @DisplayName("기본 로컬 프로필에서는 실제 액세스 토큰만 받는다")
    void requiresRealTokenByDefault() throws Exception {
        Member member = members.save(Member.create(OAuthProvider.KAKAO, "local-owner", null, null));
        String accessToken = tokens.issue(member.getMemberId()).accessToken();

        mvc.perform(get(SUMMARY).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());
        mvc.perform(get(SUMMARY).header(HttpHeaders.AUTHORIZATION, "Bearer mock-" + member.getMemberId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }
}
