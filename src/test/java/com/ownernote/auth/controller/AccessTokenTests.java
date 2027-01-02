package com.ownernote.auth.controller;

import com.ownernote.auth.domain.AuthSession;
import com.ownernote.auth.repository.AuthSessionRepository;
import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.business.domain.Business;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.support.DealFixture;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.profiles.active=prod,local,local-mock",
        "spring.datasource.url=jdbc:h2:mem:access-token",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class AccessTokenTests {

    private static final String DEAL = "/api/v1/deals/{dealId}";
    private static final String ME = "/api/v1/members/me";
    private static final LocalDate SCHEDULE = LocalDate.of(2027, 1, 2);

    @Autowired
    private SessionTokenService tokens;
    @Autowired
    private AuthSessionRepository sessions;
    @Autowired
    private EntityManager entities;
    @Autowired
    private JsonMapper mapper;

    @Autowired
    private MockMvc mvc;
    private Member owner;
    private Deal deal;
    private String ownerToken;
    private String otherToken;
    private Long otherMemberId;

    @BeforeEach
    void setUp() {
        owner = Member.create(OAuthProvider.KAKAO, "owner", null, null);
        Member other = Member.create(OAuthProvider.KAKAO, "other", null, null);
        entities.persist(owner);
        entities.persist(other);
        otherMemberId = other.getMemberId();
        Business business = Business.create(owner.getMemberId());
        entities.persist(business);
        deal = DealFixture.deal(business.getBusinessId(), "내 거래", DealStatus.ESTIMATE_CONFIRMED, null, null);
        entities.persist(deal);
        ownerToken = tokens.issue(owner.getMemberId()).accessToken();
        otherToken = tokens.issue(other.getMemberId()).accessToken();
        entities.flush();
        entities.clear();
    }

    @Test
    @DisplayName("로그인한 회원만 자기 거래를 읽고 수정할 수 있다")
    void permitsOwnerOnly() throws Exception {
        Long id = deal.getDealId();
        mvc.perform(authorized(get(DEAL, id), ownerToken))
                .andExpect(status().isOk()).andExpect(content().string("내 거래"));
        mvc.perform(scheduleRequest(id, ownerToken))
                .andExpect(status().isOk());
        entities.flush();
        entities.clear();
        assertThat(entities.find(Deal.class, id).getScheduledDate()).isEqualTo(SCHEDULE);
        assertThat(MDC.get("memberId")).isNull();
    }

    @Test
    @DisplayName("다른 회원의 거래와 없는 거래는 같은 오류로 거절하고 수정하지 않는다")
    void hidesOtherMembersDeals() throws Exception {
        Long id = deal.getDealId();
        assertError(authorized(get(DEAL, id), otherToken), 404, "RESOURCE_NOT_FOUND");
        assertError(authorized(get(DEAL, Long.MAX_VALUE), ownerToken), 404, "RESOURCE_NOT_FOUND");
        assertError(scheduleRequest(id, otherToken), 404, "RESOURCE_NOT_FOUND");
        entities.clear();
        assertThat(entities.find(Deal.class, id).getScheduledDate()).isNull();
    }

    @Test
    @DisplayName("헤더 누락, 잘못된 인증 방식, 중복 헤더와 미등록 토큰은 거절한다")
    void rejectsInvalidAuthorization() throws Exception {
        assertUnauthenticated(get(ME).param("accessToken", ownerToken));
        assertUnauthenticated(get(ME).header(HttpHeaders.AUTHORIZATION, "Basic " + ownerToken));
        assertUnauthenticated(get(ME).header(HttpHeaders.AUTHORIZATION, "Bearer "));
        assertUnauthenticated(authorized(get(ME), "x".repeat(43)));
        assertUnauthenticated(authorized(get(ME), ownerToken).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken));
        assertUnauthenticated(patch(DEAL + "/work-schedule", deal.getDealId()));
    }

    @Test
    @DisplayName("만료된 토큰과 삭제된 세션의 토큰으로는 조회할 수 없다")
    void rejectsExpiredAndRemovedSessions() throws Exception {
        AuthSession session = sessions.findAll().stream()
                .filter(item -> item.getMemberId().equals(owner.getMemberId())).findFirst().orElseThrow();
        sessions.delete(session);
        sessions.flush();
        assertUnauthenticated(authorized(get(ME), ownerToken));
        sessions.saveAndFlush(AuthSession.create(owner.getMemberId(), session.getAccessTokenHash(),
                session.getRefreshTokenHash(), Instant.now().minusSeconds(1), Instant.now().plusSeconds(60)));
        assertUnauthenticated(authorized(get(ME), ownerToken));
    }

    @Test
    @DisplayName("회원이 삭제되면 세션이 남아 있어도 접근을 거절한다")
    void rejectsRemovedMember() throws Exception {
        entities.remove(entities.find(Member.class, owner.getMemberId()));
        entities.flush();
        assertUnauthenticated(authorized(get(DEAL, deal.getDealId()), ownerToken));
    }

    @Test
    @DisplayName("공유 문서와 열람·수락 요청은 로그인 없이 통과하고 다른 경로는 보호한다")
    void permitsOnlyPublicSharedRoutes() throws Exception {
        String shared = "/api/v1/shared/share-token";
        for (var request : List.of(get(shared), post(shared + "/views"), post(shared + "/accept"))) {
            mvc.perform(request).andExpect(status().isOk());
        }
        assertUnauthenticated(patch(shared));
        assertUnauthenticated(get(shared + "/private"));
        assertUnauthenticated(get("/api/v1/deals/summary"));
        assertUnauthenticated(get("/api/v1/deals"));
        mvc.perform(authorized(get("/api/v1/deals/summary"), ownerToken)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("개발 서버 프로필에서는 로컬 임시 인증을 함께 설정해도 거래 목록에 사용할 수 없다")
    void rejectsMockAuthenticationForDealLists() throws Exception {
        for (String path : List.of("", "/summary", "/estimate-confirmed", "/work-in-progress", "/work-completed-unpaid")) {
            String url = "/api/v1/deals" + path;
            assertUnauthenticated(get(url).param("memberId", owner.getMemberId().toString()));
            assertUnauthenticated(authorized(get(url), "mock-" + owner.getMemberId()));
        }
    }

    @Test
    @DisplayName("회원 번호를 요청에 넣어도 토큰으로 확인한 회원만 조회한다")
    void ignoresClientMemberId() throws Exception {
        mvc.perform(authorized(get(ME), otherToken).param("memberId", owner.getMemberId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(otherMemberId.toString()));
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletRequestBuilder scheduleRequest(Long dealId, String token) {
        return authorized(patch(DEAL + "/work-schedule", dealId), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("workScheduledDate", SCHEDULE.toString())));
    }

    private void assertUnauthenticated(MockHttpServletRequestBuilder request) throws Exception {
        assertError(request, 401, "UNAUTHENTICATED").andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
    }

    private ResultActions assertError(MockHttpServletRequestBuilder request, int statusCode, String code) throws Exception {
        return mvc.perform(request)
                .andExpect(status().is(statusCode))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.error.code").value(code))
                .andExpect(jsonPath("$.error.retryable").value(false))
                .andExpect(jsonPath("$.error.details").isEmpty())
                .andExpect(result -> {
                    var response = result.getResponse();
                    String requestId = response.getHeader("X-Request-ID");
                    assertThat(requestId).isNotBlank();
                    assertThat(mapper.readTree(response.getContentAsByteArray()).at("/error/requestId").asString())
                            .isEqualTo(requestId);
                    assertThat(MDC.get("memberId")).isNull();
                });
    }

    @TestConfiguration
    static class DealTestConfiguration {

        @Bean
        DealTestController dealTestController(JdbcTemplate jdbc) {
            return new DealTestController(jdbc);
        }
    }

    // 거래 상세와 공유 문서가 구현되기 전에도 읽기 권한 검사를 확인한다.
    @TestComponent
    @RestController
    static class DealTestController {

        private final JdbcTemplate jdbc;

        DealTestController(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @GetMapping("/api/v1/shared/{shareToken}")
        void sharedDocument() {
            assertThat(MDC.get("memberId")).isNull();
        }

        @PostMapping({"/api/v1/shared/{shareToken}/views", "/api/v1/shared/{shareToken}/accept"})
        void sharedAction() {
            assertThat(MDC.get("memberId")).isNull();
        }

        @GetMapping(DEAL)
        String read(@PathVariable("dealId") Long dealId, @RequestAttribute("memberId") Long memberId) {
            assertThat(MDC.get("memberId")).isEqualTo(memberId.toString());
            return jdbc.queryForObject("select name from deal where deal_id = ?", String.class, dealId);
        }

    }
}
