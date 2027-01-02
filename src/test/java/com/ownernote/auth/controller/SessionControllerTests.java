package com.ownernote.auth.controller;

import com.ownernote.auth.controller.dto.SessionTokens;
import com.ownernote.auth.domain.AuthSession;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.auth.repository.UsedRefreshTokenRepository;
import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:session-controller")
class SessionControllerTests {

    private static final String REFRESH = "/api/v1/auth/refresh";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String ME = "/api/v1/members/me";

    @Autowired
    private MemberRepository members;
    @Autowired
    private AuthSessionRepository sessions;
    @Autowired
    private UsedRefreshTokenRepository usedTokens;
    @Autowired
    private SessionTokenService sessionTokens;
    @Autowired
    private JsonMapper mapper;

    @Autowired
    private MockMvc mvc;
    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = members.save(Member.create(OAuthProvider.KAKAO, "session-owner", null, null)).getMemberId();
    }

    @AfterEach
    void cleanUp() {
        usedTokens.deleteAll();
        sessions.deleteAll();
        members.deleteAll();
        assertThat(MDC.get("memberId")).isNull();
    }

    @Test
    @DisplayName("갱신하면 새 토큰을 발급하고 기존 액세스 토큰을 폐기하며 세션 만료 시각을 유지한다")
    void rotatesBothTokensOnTheSameSession() throws Exception {
        SessionTokens original = sessionTokens.issue(memberId);
        AuthSession issued = sessions.findByAccessTokenHash(hash(original.accessToken())).orElseThrow();
        SessionTokens rotated = refresh(original.refreshToken());

        assertThat(rotated.accessToken()).isNotEqualTo(original.accessToken());
        assertThat(rotated.refreshToken()).isNotEqualTo(original.refreshToken());
        assertThat(rotated.tokenType()).isEqualTo("Bearer");
        assertThat(sessions.count()).isOne();
        assertThat(usedTokens.findByRefreshTokenHash(hash(original.refreshToken()))).isPresent();
        AuthSession updated = sessions.findByAccessTokenHash(hash(rotated.accessToken())).orElseThrow();
        assertThat(updated.getAuthSessionId()).isEqualTo(issued.getAuthSessionId());
        assertThat(updated.getRefreshTokenExpiresAt()).isEqualTo(issued.getRefreshTokenExpiresAt());
        me(original.accessToken()).andExpect(status().isUnauthorized());
        me(rotated.accessToken()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("사용한 갱신 토큰을 다시 제출하면 해당 기기의 세션만 종료한다")
    void closesOnlyTheReplayedSession() throws Exception {
        SessionTokens first = sessionTokens.issue(memberId);
        SessionTokens otherDevice = sessionTokens.issue(memberId);
        SessionTokens rotated = refresh(first.refreshToken());

        assertInvalidRefresh(first.refreshToken());
        me(rotated.accessToken()).andExpect(status().isUnauthorized());
        assertInvalidRefresh(rotated.refreshToken());
        me(otherDevice.accessToken()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("동시에 같은 갱신 토큰을 두 번 보내면 한 번만 발급되고 재사용으로 세션이 종료된다")
    void detectsConcurrentReuse() throws Exception {
        SessionTokens original = sessionTokens.issue(memberId);
        CyclicBarrier start = new CyclicBarrier(2);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return request(REFRESH, original.refreshToken()).andReturn().getResponse();
            });
            var second = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return request(REFRESH, original.refreshToken()).andReturn().getResponse();
            });
            var results = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));

            assertThat(results).extracting(response -> response.getStatus()).containsExactlyInAnyOrder(200, 401);
            var success = results.stream().filter(response -> response.getStatus() == 200).findFirst().orElseThrow();
            SessionTokens issued = mapper.readValue(success.getContentAsByteArray(), SessionTokens.class);
            me(issued.accessToken()).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @DisplayName("로그아웃을 반복해도 204이고 다른 기기의 토큰은 유지한다")
    void logsOutCurrentDeviceOnly() throws Exception {
        SessionTokens first = sessionTokens.issue(memberId);
        SessionTokens otherDevice = sessionTokens.issue(memberId);

        assertNoContent(first.refreshToken());
        assertNoContent(first.refreshToken());
        assertNoContent("unknown-token");
        me(first.accessToken()).andExpect(status().isUnauthorized());
        assertInvalidRefresh(first.refreshToken());
        me(otherDevice.accessToken()).andExpect(status().isOk());
        assertThat(refresh(otherDevice.refreshToken()).accessToken()).isNotBlank();
    }

    @Test
    @DisplayName("이미 교체된 토큰으로 로그아웃하면 새 토큰을 폐기하지 않는다")
    void treatsUsedLogoutTokenAsAlreadyInvalid() throws Exception {
        SessionTokens old = sessionTokens.issue(memberId);
        SessionTokens current = refresh(old.refreshToken());

        assertNoContent(old.refreshToken());
        me(current.accessToken()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("액세스 토큰이 만료됐어도 갱신 가능하며 남은 세션 시간까지만 유효한 토큰을 발급한다")
    void permitsRefreshAfterAccessExpires() throws Exception {
        Instant now = Instant.now();
        AuthSession session = sessions.save(AuthSession.create(memberId, hash("expired-access"), hash("current-refresh"),
                now.minusSeconds(10), now.plusSeconds(120)));

        SessionTokens rotated = refresh("current-refresh");

        assertThat(rotated.accessTokenExpiresIn()).isBetween(1, 120);
        assertThat(rotated.refreshTokenExpiresIn()).isEqualTo(rotated.accessTokenExpiresIn());
        AuthSession updated = sessions.findById(session.getAuthSessionId()).orElseThrow();
        assertThat(updated.getAccessTokenExpiresAt()).isEqualTo(updated.getRefreshTokenExpiresAt());
        me(rotated.accessToken()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("세션이 만료된 토큰은 갱신할 수 없고 로그아웃은 204를 반환한다")
    void rejectsExpiredRefreshToken() throws Exception {
        Instant now = Instant.now();
        sessions.save(AuthSession.create(memberId, hash("expired-access"), hash("expired-refresh"),
                now.minusSeconds(120), now.minusSeconds(60)));

        assertInvalidRefresh("expired-refresh");
        assertNoContent("expired-refresh");
        assertInvalidRefresh("unknown-token");
        assertThat(usedTokens.count()).isZero();
    }

    @Test
    @DisplayName("두 API 모두 갱신 토큰 누락과 JSON·본문 제한 오류를 처리한다")
    void validatesBothRequestBodies() throws Exception {
        for (String path : List.of(REFRESH, LOGOUT)) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("refreshToken"))
                    .andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
            request(path, "a".repeat(513)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("MAX_LENGTH_EXCEEDED"));
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(" ".repeat(65537)))
                    .andExpect(status().is(413)).andExpect(jsonPath("$.error.code").value("REQUEST_TOO_LARGE"));
            mvc.perform(post(path).contentType(MediaType.TEXT_PLAIN).content("token"))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(jsonPath("$.error.code").value("UNSUPPORTED_MEDIA_TYPE"));
        }
    }

    private SessionTokens refresh(String token) throws Exception {
        byte[] body = request(REFRESH, token).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        return mapper.readValue(body, SessionTokens.class);
    }

    private void assertInvalidRefresh(String token) throws Exception {
        request(REFRESH, token).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("REFRESH_TOKEN_INVALID"))
                .andExpect(jsonPath("$.error.retryable").value(false))
                .andExpect(result -> assertThat(mapper.readTree(result.getResponse().getContentAsByteArray())
                        .at("/error/requestId").asString()).isEqualTo(result.getResponse().getHeader("X-Request-ID")));
    }

    private void assertNoContent(String token) throws Exception {
        request(LOGOUT, token).andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    private ResultActions request(String path, String token) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new RefreshPayload(token))))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String hash(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    }

    private record RefreshPayload(String refreshToken) {
    }
}
