package com.ownernote.auth.service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.ownernote.auth.controller.dto.AppleChallenge;
import com.ownernote.auth.controller.dto.AppleFullName;
import com.ownernote.auth.controller.dto.AppleLoginRequest;
import com.ownernote.auth.domain.AppleLoginChallenge;
import com.ownernote.auth.repository.AppleLoginChallengeRepository;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:apple-login")
class AppleLoginTests {

    private static final String APPLE = "/api/v1/auth/social/apple";
    private static final String CLIENT_ID = "org.example.ownernote";
    private static final String CLIENT_SECRET = "test-client-secret";
    private static final String CODE = "test-authorization-code";
    private static final String SUBJECT = "apple-test-member";

    @Autowired
    private AppleLoginChallengeRepository challenges;
    @Autowired
    private AuthSessionRepository sessions;
    @Autowired
    private MemberRepository members;
    @Autowired
    private JsonMapper mapper;
    @Autowired
    private AppleStub apple;

    @Autowired
    private MockMvc mvc;

    @AfterEach
    void tearDown() {
        apple.tokens().verify();
        apple.tokens().reset();
        sessions.deleteAll();
        members.deleteAll();
        challenges.deleteAll();
    }

    @Test
    @DisplayName("유효한 Apple 토큰과 코드로 최초 가입하고 재로그인해도 회원과 이름이 유지된다")
    void signsUpAndLogsInAgain() throws Exception {
        AppleChallenge first = start();
        String firstIdentity = token(first.nonce(), CLIENT_ID, SUBJECT, Instant.now().plusSeconds(300), apple.key());
        expectCodeExchange(firstIdentity);
        byte[] firstResponse = login(first, firstIdentity, new AppleFullName("홍", "사장"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isNewMember").value(true))
                .andExpect(jsonPath("$.member.provider").value("APPLE"))
                .andExpect(jsonPath("$.member.displayName").value("홍사장"))
                .andExpect(jsonPath("$.member.email").isEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode firstLogin = mapper.readTree(firstResponse);

        apple.tokens().verify();
        apple.tokens().reset();
        AppleChallenge second = start();
        String secondIdentity = token(second.nonce(), CLIENT_ID, SUBJECT, Instant.now().plusSeconds(300), apple.key());
        expectCodeExchange(secondIdentity);
        byte[] response = login(second, secondIdentity, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.isNewMember").value(false))
                .andExpect(jsonPath("$.member.displayName").value("홍사장"))
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode secondLogin = mapper.readTree(response);
        assertThat(secondLogin.at("/member/memberId").asString()).isEqualTo(firstLogin.at("/member/memberId").asString());
        assertThat(secondLogin.path("accessToken")).isNotEqualTo(firstLogin.path("accessToken"));
        assertThat(members.count()).isOne();
        assertThat(sessions.count()).isEqualTo(2);
        mvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + secondLogin.path("accessToken").asString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.provider").value("APPLE"));
    }

    @Test
    @DisplayName("만료되거나 이미 사용된 Apple 로그인 시도는 새 토큰을 발급하지 않는다")
    void rejectsExpiredAndConsumedChallenge() throws Exception {
        AppleChallenge challenge = start();
        String identity = token(challenge.nonce(), CLIENT_ID, SUBJECT, Instant.now().plusSeconds(300), apple.key());
        expectCodeExchange(identity);
        login(challenge, identity, null).andExpect(status().isOk());
        login(challenge, identity, null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("APPLE_CHALLENGE_INVALID"));

        var expired = AppleLoginChallenge.create("expired", "nonce", Instant.now().minusSeconds(1));
        challenges.save(expired);
        login(new AppleChallenge("expired", "nonce", 0), identity, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("APPLE_CHALLENGE_INVALID"));
        assertThat(sessions.count()).isOne();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "another-nonce")
    @DisplayName("앱이 전달한 ID 토큰의 nonce가 없거나 다르면 인가 코드를 교환하지 않는다")
    void rejectsInvalidIdentityNonce(String nonce) throws Exception {
        AppleChallenge challenge = start();
        login(challenge, token(nonce, CLIENT_ID, SUBJECT, Instant.now().plusSeconds(300), apple.key()), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("APPLE_CHALLENGE_INVALID"));
        assertThat(members.count()).isZero();
    }

    @Test
    @DisplayName("서명, 발급 대상 또는 만료 시각이 유효하지 않은 토큰을 거절한다")
    void rejectsInvalidToken() throws Exception {
        AppleChallenge challenge = start();
        Instant validUntil = Instant.now().plusSeconds(300);
        RSAKey wrongKey = new RSAKeyGenerator(2048).keyID(apple.key().getKeyID()).generate();
        assertInvalid(challenge, token(challenge.nonce(), CLIENT_ID, SUBJECT, validUntil, wrongKey));
        assertInvalid(challenge, token(challenge.nonce(), "org.example.other", SUBJECT, validUntil, apple.key()));
        assertInvalid(challenge, token(challenge.nonce(), CLIENT_ID, SUBJECT, Instant.now().minusSeconds(1), apple.key()));
        assertThat(members.count()).isZero();
    }

    @Test
    @DisplayName("Apple이 만료된 인가 코드를 거절하면 같은 로그인 시도를 다시 쓸 수 없다")
    void doesNotRetryRejectedAuthorizationCode() throws Exception {
        AppleChallenge challenge = start();
        String identity = token(challenge.nonce(), CLIENT_ID, SUBJECT, Instant.now().plusSeconds(300), apple.key());
        apple.tokens().expect(requestTo(AppleClient.ISSUER + "/auth/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\"}"));
        assertInvalid(challenge, identity);
        login(challenge, identity, null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("APPLE_CHALLENGE_INVALID"));
        assertThat(sessions.count()).isZero();
    }

    @Test
    @DisplayName("인가 코드로 조회한 Apple 사용자 ID가 앱의 ID 토큰과 다르면 회원이나 토큰을 만들지 않는다")
    void rejectsAuthorizationCodeForDifferentMember() throws Exception {
        AppleChallenge challenge = start();
        Instant deadline = Instant.now().plusSeconds(300);
        expectCodeExchange(token(challenge.nonce(), CLIENT_ID, "other-member", deadline, apple.key()));
        assertInvalid(challenge, token(challenge.nonce(), CLIENT_ID, SUBJECT, deadline, apple.key()));
        assertThat(members.findByOauthProviderAndSocialUserId(OAuthProvider.APPLE, SUBJECT)).isEmpty();
        assertThat(sessions.count()).isZero();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "another-nonce")
    @DisplayName("코드 교환으로 받은 ID 토큰의 nonce가 없거나 다르면 회원이나 세션을 만들지 않는다")
    void rejectsInvalidCodeExchangeNonce(String nonce) throws Exception {
        AppleChallenge challenge = start();
        Instant deadline = Instant.now().plusSeconds(300);
        expectCodeExchange(token(nonce, CLIENT_ID, SUBJECT, deadline, apple.key()));

        assertInvalid(challenge, token(challenge.nonce(), CLIENT_ID, SUBJECT, deadline, apple.key()));
        assertThat(members.count()).isZero();
        assertThat(sessions.count()).isZero();
    }

    @Test
    @DisplayName("Apple 시작 요청은 빈 객체만 받고 로그인에 필요한 값이 빠지면 400을 반환한다")
    void validatesRequestPayloads() throws Exception {
        mvc.perform(post(APPLE + "/challenges").contentType(MediaType.APPLICATION_JSON).content("{\"unexpected\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].code").value("UNKNOWN_FIELD"));
        mvc.perform(post(APPLE).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("challengeId"));
    }

    private AppleChallenge start() throws Exception {
        byte[] content = mvc.perform(post(APPLE + "/challenges").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.expiresIn").value(300)).andReturn().getResponse().getContentAsByteArray();
        return mapper.readValue(content, AppleChallenge.class);
    }

    private ResultActions login(AppleChallenge challenge, String identity, AppleFullName name) throws Exception {
        AppleLoginRequest request = new AppleLoginRequest(challenge.challengeId(), identity, CODE, name);
        return mvc.perform(post(APPLE).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(request)))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
    }

    private void assertInvalid(AppleChallenge challenge, String identity) throws Exception {
        login(challenge, identity, null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_PROVIDER_CREDENTIAL"));
    }

    private void expectCodeExchange(String identity) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", CLIENT_ID);
        form.add("client_secret", CLIENT_SECRET);
        form.add("code", CODE);
        apple.tokens().expect(requestTo(AppleClient.ISSUER + "/auth/token"))
                .andExpect(method(HttpMethod.POST)).andExpect(content().formData(form))
                .andRespond(withSuccess("{\"id_token\":\"" + identity + "\"}", MediaType.APPLICATION_JSON));
    }

    private String token(String nonce, String clientId, String subject, Instant expiresAt, RSAKey key) throws JOSEException {
        var claims = new JWTClaimsSet.Builder().issuer(AppleClient.ISSUER).audience(clientId).subject(subject)
                .expirationTime(Date.from(expiresAt)).issueTime(Date.from(Instant.now().minusSeconds(5)))
                .claim("nonce", nonce).build();
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }

    @TestConfiguration
    static class AppleConfiguration {

        @Bean
        AppleStub appleStub() throws JOSEException {
            RSAKey key = new RSAKeyGenerator(2048).keyID("apple-test-key").generate();
            var rest = new RestTemplate();
            MockRestServiceServer.bindTo(rest).build().expect(ExpectedCount.manyTimes(),
                            requestTo(AppleClient.ISSUER + "/auth/keys"))
                    .andRespond(withSuccess(new JWKSet(key.toPublicJWK()).toString(), MediaType.APPLICATION_JSON));
            RestClient.Builder client = RestClient.builder().baseUrl(AppleClient.ISSUER);
            MockRestServiceServer tokens = MockRestServiceServer.bindTo(client).build();
            return new AppleStub(key, tokens, new AppleClient(CLIENT_ID, CLIENT_SECRET, AppleClient.decoder(rest), client.build()));
        }

        @Bean
        @Primary
        AppleClient testAppleClient(AppleStub stub) {
            return stub.client();
        }
    }

    record AppleStub(RSAKey key, MockRestServiceServer tokens, AppleClient client) {
    }
}
