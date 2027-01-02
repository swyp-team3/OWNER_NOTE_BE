package com.ownernote.auth.service;

import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:kakao-login")
class KakaoLoginTests {

    private static final String LOGIN = "/api/v1/auth/social/kakao";
    private static final String TOKEN_INFO = "https://kapi.kakao.com/v1/user/access_token_info";
    private static final String USER_INFO = "https://kapi.kakao.com/v2/user/me";
    private static final String VALID_TOKEN = """
            {"id":123456789,"app_id":1234,"expires_in":7199}""";

    @Autowired
    private MemberRepository members;
    @MockitoSpyBean
    private AuthSessionRepository sessions;
    @Autowired
    private JsonMapper mapper;
    @Autowired
    private MockRestServiceServer kakao;

    @Autowired
    private MockMvc mvc;

    @AfterEach
    void cleanUp() {
        sessions.deleteAll();
        members.deleteAll();
        kakao.verify();
        kakao.reset();
        assertThat(MDC.get("memberId")).isNull();
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    @DisplayName("첫 가입과 재로그인에서 회원 ID는 유지하고 서비스 토큰 두 개를 새로 발급한다")
    void signsUpAndLogsInAgain() throws Exception {
        String user = """
                {"id":123456789,"connected_at":"2026-12-30T00:00:00Z",
                 "kakao_account":{"profile":{"nickname":"김사장","thumbnail_image_url":"https://example.org/photo"}}}""";
        expectLogin("first", user);
        expectLogin("returning", user);

        JsonNode first = login("first", true);
        JsonNode second = login("returning", false);

        assertThat(members.count()).isOne();
        assertThat(sessions.count()).isEqualTo(2);
        Member member = members.findByOauthProviderAndSocialUserId(OAuthProvider.KAKAO, "123456789").orElseThrow();
        assertThat(first.at("/member/memberId").asString()).isEqualTo(member.getMemberId().toString());
        assertThat(second.path("member")).isEqualTo(first.path("member"));
        assertThat(first.at("/member/displayName").asString()).isEqualTo("김사장");
        assertThat(first.at("/member/email").isNull()).isTrue();
        assertThat(first.path("accessToken")).isNotEqualTo(second.path("accessToken"));
        assertThat(first.path("refreshToken")).isNotEqualTo(second.path("refreshToken"));
        assertSession(first, member.getMemberId());
        assertSession(second, member.getMemberId());

        mvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + second.path("accessToken").asString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(member.getMemberId().toString()))
                .andExpect(jsonPath("$.provider").value("KAKAO"));
        mvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + second.path("refreshToken").asString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("세션 저장이 실패하면 최초 가입도 취소하고 일시 장애를 반환한다")
    void rollsBackRegistrationWhenSessionStorageFails() throws Exception {
        expectLogin("first", "{\"id\":123456789}");
        doThrow(new TransientDataAccessResourceException("세션 저장 실패")).when(sessions).save(any());

        assertFailure("first", 503, "AUTH_TEMPORARILY_UNAVAILABLE");
    }

    @Test
    @DisplayName("같은 이메일과 소셜 사용자 ID라도 애플 회원과 카카오 회원은 별도로 가입한다")
    void keepsProvidersSeparate() throws Exception {
        Member apple = members.save(Member.create(OAuthProvider.APPLE, "123456789", "owner@example.org", "사장님"));
        expectLogin("kakao", """
                {"id":123456789,"kakao_account":{"email":"owner@example.org",
                 "is_email_valid":true,"is_email_verified":true}}""");

        JsonNode result = login("kakao", true);

        assertThat(result.at("/member/memberId").asString()).isNotEqualTo(apple.getMemberId().toString());
        assertThat(result.at("/member/email").asString()).isEqualTo("owner@example.org");
        assertThat(result.at("/member/displayName").isNull()).isTrue();
        assertThat(members.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("카카오 프로필과 이메일 동의가 없어도 가입할 수 있다")
    void acceptsMissingProfile() throws Exception {
        expectLogin("no-profile", "{\"id\":123456789}");
        JsonNode result = login("no-profile", true);
        assertThat(result.at("/member/displayName").isNull()).isTrue();
        assertThat(result.at("/member/email").isNull()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"4321, 7200", "1234, 0"})
    @DisplayName("다른 앱에서 발급했거나 만료된 토큰은 사용자 조회 전에 거절한다")
    void rejectsWrongAppOrExpiredToken(long appId, int expiresIn) throws Exception {
        kakao.expect(requestTo(TOKEN_INFO)).andRespond(withSuccess(
                "{\"id\":123456789,\"app_id\":%d,\"expires_in\":%d}".formatted(appId, expiresIn),
                MediaType.APPLICATION_JSON));
        assertFailure("invalid", 401, "INVALID_PROVIDER_CREDENTIAL");
    }

    @Test
    @DisplayName("토큰에 연결된 사용자와 조회한 사용자가 다르면 가입하지 않는다")
    void rejectsDifferentUser() throws Exception {
        expectLogin("wrong-user", "{\"id\":987654321}");
        assertFailure("wrong-user", 401, "INVALID_PROVIDER_CREDENTIAL");
    }

    @Test
    @DisplayName("카카오가 토큰을 거절하면 재로그인 오류를 반환한다")
    void rejectsInvalidCredentials() throws Exception {
        kakao.expect(requestTo(TOKEN_INFO)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertFailure("invalid", 401, "INVALID_PROVIDER_CREDENTIAL");
    }

    @Test
    @DisplayName("카카오 응답에 앱 ID가 없으면 제공자 오류를 반환한다")
    void rejectsIncompleteResponse() throws Exception {
        kakao.expect(requestTo(TOKEN_INFO)).andRespond(withSuccess("{\"id\":123}", MediaType.APPLICATION_JSON));
        assertFailure("invalid", 502, "SOCIAL_PROVIDER_ERROR");
    }

    @Test
    @DisplayName("카카오 응답이 지연되면 시간 초과 오류를 반환한다")
    void handlesTimeout() throws Exception {
        kakao.expect(requestTo(TOKEN_INFO)).andRespond(request -> {
            throw new HttpTimeoutException("timeout");
        });
        assertFailure("timeout", 504, "SOCIAL_PROVIDER_TIMEOUT");
    }

    @Test
    @DisplayName("카카오 호출 한도를 초과하면 재시도 대기 시간을 전달한다")
    void handlesRateLimit() throws Exception {
        kakao.expect(requestTo(TOKEN_INFO)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, "45"));
        assertFailure("limited", 429, "RATE_LIMITED")
                .andExpect(jsonPath("$.error.retryable").value(true))
                .andExpect(result -> assertThat(result.getResponse().getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("45"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{}|accessToken|REQUIRED", "{\"accessToken\":null}|accessToken|REQUIRED",
            "{\"accessToken\":123}|accessToken|INVALID_TYPE", "{\"accessToken\":\" \"}|accessToken|BLANK",
            "{\"accessToken\":\"a b\"}|accessToken|INVALID_VALUE",
            "{\"accessToken\":\"a\",\"extra\":1}|extra|UNKNOWN_FIELD"
    })
    @DisplayName("토큰 누락과 형식 오류, 정의되지 않은 필드는 필드별 오류로 반환한다")
    void rejectsInvalidFields(String body, String field, String code) throws Exception {
        request(body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[0].field").value(field))
                .andExpect(jsonPath("$.error.details[0].code").value(code));
    }

    @Test
    @DisplayName("잘못된 JSON, 토큰 길이 초과, 본문 크기 초과, 다른 미디어 타입을 구분한다")
    void rejectsInvalidBody() throws Exception {
        request("{").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
        request("").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("INVALID_JSON"));
        request("{\"accessToken\":\"" + "a".repeat(4097) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].code").value("MAX_LENGTH_EXCEEDED"));
        request(" ".repeat(65537)).andExpect(status().is(413))
                .andExpect(jsonPath("$.error.code").value("REQUEST_TOO_LARGE"));
        mvc.perform(post(LOGIN).contentType(MediaType.TEXT_PLAIN).content("token"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    private void expectLogin(String token, String user) {
        kakao.expect(requestTo(TOKEN_INFO)).andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withSuccess(VALID_TOKEN, MediaType.APPLICATION_JSON));
        kakao.expect(requestTo(USER_INFO)).andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withSuccess(user, MediaType.APPLICATION_JSON));
    }

    private JsonNode login(String token, boolean isNew) throws Exception {
        byte[] body = request("{\"accessToken\":\"" + token + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isNewMember").value(isNew))
                .andExpect(jsonPath("$.member.provider").value("KAKAO"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessTokenExpiresIn").value(900))
                .andExpect(jsonPath("$.refreshTokenExpiresIn").value(2592000))
                .andReturn().getResponse().getContentAsByteArray();
        return mapper.readTree(body);
    }

    private ResultActions assertFailure(String token, int statusCode, String code) throws Exception {
        ResultActions result = request("{\"accessToken\":\"" + token + "\"}")
                .andExpect(status().is(statusCode))
                .andExpect(jsonPath("$.error.code").value(code))
                .andExpect(jsonPath("$.error.details").isEmpty());
        assertThat(members.count()).isZero();
        assertThat(sessions.count()).isZero();
        return result;
    }

    private ResultActions request(String body) throws Exception {
        return mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(result -> {
                    var response = result.getResponse();
                    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
                    String requestId = response.getHeader("X-Request-ID");
                    assertThat(requestId).isNotBlank();
                    if (response.getStatus() >= 400) {
                        JsonNode error = mapper.readTree(response.getContentAsByteArray()).path("error");
                        assertThat(error.path("requestId").asString()).isEqualTo(requestId);
                    }
                });
    }

    private void assertSession(JsonNode result, Long memberId) throws Exception {
        String access = result.path("accessToken").asString();
        String refresh = result.path("refreshToken").asString();
        assertThat(access).isNotBlank().isNotEqualTo(refresh);
        assertThat(refresh).isNotBlank();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        String accessHash = HexFormat.of().formatHex(digest.digest(access.getBytes(StandardCharsets.US_ASCII)));
        String refreshHash = HexFormat.of().formatHex(digest.digest(refresh.getBytes(StandardCharsets.US_ASCII)));
        assertThat(sessions.findAll()).anySatisfy(session -> {
            assertThat(session.getMemberId()).isEqualTo(memberId);
            assertThat(session.getAccessTokenHash()).isEqualTo(accessHash);
            assertThat(session.getRefreshTokenHash()).isEqualTo(refreshHash);
            assertThat(session.getAccessTokenExpiresAt()).isAfter(Instant.now());
            assertThat(session.getRefreshTokenExpiresAt()).isAfter(session.getAccessTokenExpiresAt());
        });
    }

    @TestConfiguration
    static class KakaoTestConfiguration {

        private final RestClient.Builder builder = RestClient.builder().baseUrl("https://kapi.kakao.com");

        @Bean
        MockRestServiceServer kakaoServer() {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        @Primary
        KakaoClient testKakaoClient(MockRestServiceServer server) {
            return new KakaoClient(1234L, builder.build());
        }
    }
}
