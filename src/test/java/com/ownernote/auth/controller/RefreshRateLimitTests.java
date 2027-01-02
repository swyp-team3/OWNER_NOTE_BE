package com.ownernote.auth.controller;

import com.ownernote.auth.service.AuthQueryService;
import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:refresh-rate-limit",
        "ownernote.auth.refresh.max-requests=2"
})
@Transactional
class RefreshRateLimitTests {

    private static final String REFRESH = "/api/v1/auth/refresh";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String CLIENT = "192.0.2.10";
    private static final String OTHER_CLIENT = "192.0.2.11";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JsonMapper mapper;
    @Autowired
    private MemberRepository members;
    @Autowired
    private SessionTokenService sessions;
    @Autowired
    private AuthQueryService queries;

    @Test
    @DisplayName("갱신 한도를 넘으면 토큰을 소비하기 전에 429와 Retry-After를 반환한다")
    void rejectsRefreshBeforeConsumingToken() throws Exception {
        Member member = members.save(Member.create(OAuthProvider.KAKAO, "rate-limit-member", null, null));
        var tokens = sessions.issue(member.getMemberId());
        var logoutTokens = sessions.issue(member.getMemberId());
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(request(REFRESH, CLIENT, "unknown-token")).andExpect(status().isUnauthorized());
        }

        mvc.perform(request(REFRESH, CLIENT, tokens.refreshToken()))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "25"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.error.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.error.retryable").value(true))
                .andExpect(result -> assertThat(mapper.readTree(result.getResponse().getContentAsByteArray())
                        .at("/error/requestId").asString()).isEqualTo(result.getResponse().getHeader("X-Request-ID")));

        assertThat(queries.authenticate(tokens.accessToken())).isEqualTo(member.getMemberId());
        mvc.perform(request(REFRESH, OTHER_CLIENT, tokens.refreshToken())).andExpect(status().isOk());
        mvc.perform(request(LOGOUT, CLIENT, logoutTokens.refreshToken()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    private MockHttpServletRequestBuilder request(String path, String address, String token) {
        return post(path).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("refreshToken", token)))
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                });
    }

    @TestConfiguration
    static class RateLimitClockConfiguration {

        @Bean
        @Primary
        Clock rateLimitClock() {
            return Clock.fixed(Instant.parse("2027-01-02T00:00:05Z"), ZoneOffset.UTC);
        }
    }
}
