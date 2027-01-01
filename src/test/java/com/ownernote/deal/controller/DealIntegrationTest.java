package com.ownernote.deal.controller;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.estimate.repository.EstimateSendHistoryRepository;
import com.ownernote.support.DealFixture;
import com.ownernote.support.EstimateFixture;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DealIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Clock clock;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private DealRepository dealRepository;

    @Autowired
    private EstimateRepository estimateRepository;

    @Autowired
    private EstimateSendHistoryRepository estimateSendHistoryRepository;

    @Autowired
    private EntityManager entityManager;

    @Nested
    @DisplayName("홈 요약 조회 (GET /api/v1/deals/summary)")
    class GetSummary {

        private static final String PATH = "/api/v1/deals/summary";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(get(PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"))
                    .andExpect(jsonPath("$.error.retryable").value(false));
        }

        @Test
        @DisplayName("거래가 없는 회원은 hasDeals가 false이고 모든 건수가 0이다")
        void returnsZeroCountsWithoutDeals() throws Exception {
            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.hasDeals").value(false))
                    .andExpect(jsonPath("$.estimateConfirmedCount").value(0))
                    .andExpect(jsonPath("$.workInProgressCount").value(0))
                    .andExpect(jsonPath("$.workInProgressScheduledTodayCount").value(0))
                    .andExpect(jsonPath("$.workCompletedOrPaymentPendingCount").value(0))
                    .andExpect(jsonPath("$.workCompletedBeforeInvoiceCount").value(0))
                    .andExpect(jsonPath("$.paymentPendingCount").value(0))
                    .andExpect(jsonPath("$.paymentPendingOverdueCount").value(0));
        }

        @Test
        @DisplayName("로그인한 회원의 거래만 상태와 한국 날짜 기준으로 집계한다")
        void summarizesDealsOfLoginMember() throws Exception {
            LocalDate today = LocalDate.now(clock);
            Long businessId = saveBusiness(1L);
            Long otherBusinessId = saveBusiness(2L);

            saveDeal(businessId, DealStatus.ESTIMATE_CONFIRMED, null, null);
            saveDeal(businessId, DealStatus.ESTIMATE_CONFIRMED, null, null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, today.atTime(10, 0), null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, today.plusDays(1).atTime(10, 0), null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, null, null);
            saveDeal(businessId, DealStatus.WORK_COMPLETED, null, null);
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, today.minusDays(1));
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, today);
            saveDeal(businessId, DealStatus.PAYMENT_COMPLETED, null, today.minusDays(5));
            saveDeal(otherBusinessId, DealStatus.ESTIMATE_CONFIRMED, null, null);
            saveDeal(otherBusinessId, DealStatus.PAYMENT_PENDING, null, today.minusDays(1));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.hasDeals").value(true))
                    .andExpect(jsonPath("$.estimateConfirmedCount").value(2))
                    .andExpect(jsonPath("$.workInProgressCount").value(3))
                    .andExpect(jsonPath("$.workInProgressScheduledTodayCount").value(1))
                    .andExpect(jsonPath("$.workCompletedOrPaymentPendingCount").value(3))
                    .andExpect(jsonPath("$.workCompletedBeforeInvoiceCount").value(1))
                    .andExpect(jsonPath("$.paymentPendingCount").value(2))
                    .andExpect(jsonPath("$.paymentPendingOverdueCount").value(1));
        }
    }

    @Nested
    @DisplayName("전체 거래 목록 조회 (GET /api/v1/deals)")
    class GetDeals {

        private static final String PATH = "/api/v1/deals";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(get(PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("month를 생략하면 한국 시간 기준 이번 달에 견적서를 처음 보낸 거래만 반환한다")
        void defaultsToCurrentMonth() throws Exception {
            YearMonth thisMonth = YearMonth.now(clock);
            Long businessId = saveBusiness(1L);
            saveDealSentAt(businessId, "이번 달", DealStatus.ESTIMATE_SENT, thisMonth.atDay(1).atTime(9, 0));
            saveDealSentAt(businessId, "지난달", DealStatus.ESTIMATE_SENT, thisMonth.minusMonths(1).atEndOfMonth().atTime(9, 0));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCount").value(1))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("이번 달"));
        }

        @Test
        @DisplayName("month를 지정하면 그 달에 견적서를 처음 보낸 거래만 반환한다")
        void filtersByGivenMonth() throws Exception {
            Long businessId = saveBusiness(1L);
            saveDealSentAt(businessId, "11월", DealStatus.ESTIMATE_SENT, LocalDateTime.of(2026, 11, 15, 9, 0));
            saveDealSentAt(businessId, "10월", DealStatus.ESTIMATE_SENT, LocalDateTime.of(2026, 10, 15, 9, 0));

            mockMvc.perform(get(PATH).param("month", "2026-11").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("11월"));
        }

        @Test
        @DisplayName("월 경계는 한국 시간 기준이라 말일 마지막 순간은 그 달에, 다음 달 1일 0시는 다음 달에 속한다")
        void includesMonthBoundariesInKoreaTime() throws Exception {
            Long businessId = saveBusiness(1L);
            saveDealSentAt(businessId, "11월 말", DealStatus.ESTIMATE_SENT, LocalDateTime.of(2026, 11, 30, 23, 59, 59));
            saveDealSentAt(businessId, "12월 초", DealStatus.ESTIMATE_SENT, LocalDateTime.of(2026, 12, 1, 0, 0, 0));

            mockMvc.perform(get(PATH).param("month", "2026-11").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("11월 말"));
            mockMvc.perform(get(PATH).param("month", "2026-12").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("12월 초"));
        }

        @Test
        @DisplayName("견적서를 여러 번 보낸 거래는 가장 처음 보낸 날의 달에만 나타난다")
        void usesFirstSendDateOnly() throws Exception {
            Long businessId = saveBusiness(1L);
            Long dealId = saveDealSentAt(businessId, "재발송", DealStatus.ESTIMATE_SENT, LocalDateTime.of(2026, 11, 20, 9, 0));
            sendAgain(dealId, LocalDateTime.of(2026, 12, 3, 9, 0));

            mockMvc.perform(get(PATH).param("month", "2026-12").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(0));
            mockMvc.perform(get(PATH).param("month", "2026-11").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1));
        }

        @Test
        @DisplayName("거래가 없는 달은 빈 목록과 totalCount 0을 반환한다")
        void returnsEmptyListForMonthWithoutDeals() throws Exception {
            mockMvc.perform(get(PATH).param("month", "2026-01").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        @DisplayName("이번 달 다음 달을 조회하면 400 VALIDATION_FAILED를 반환한다")
        void rejectsFutureMonth() throws Exception {
            String nextMonth = YearMonth.now(clock).plusMonths(1).toString();

            mockMvc.perform(get(PATH).param("month", nextMonth).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("month"));
        }

        @Test
        @DisplayName("month 형식이 yyyy-MM이 아니면 400 VALIDATION_FAILED를 반환한다")
        void rejectsMalformedMonth() throws Exception {
            mockMvc.perform(get(PATH).param("month", "2026-13").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("month"));
        }

        @Test
        @DisplayName("지원하지 않는 HTTP 메서드는 500이 아니라 스프링의 기본 오류 상태로 응답한다")
        void doesNotTurnUnsupportedMethodInto500() throws Exception {
            mockMvc.perform(post(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isMethodNotAllowed());
        }

        @Test
        @DisplayName("이번 달은 조회할 수 있다")
        void acceptsCurrentMonth() throws Exception {
            mockMvc.perform(get(PATH).param("month", YearMonth.now(clock).toString()).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("status를 생략하면 모든 상태의 거래를 반환한다")
        void returnsAllStatusesWithoutStatusFilter() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            for (DealStatus dealStatus : DealStatus.values()) {
                if (dealStatus == DealStatus.ESTIMATE_VIEWED) {
                    continue;
                }
                saveDealSentAt(businessId, dealStatus.name(), dealStatus, sentAt);
            }

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCount").value(DealStatus.values().length - 1));
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ESTIMATE_VIEWED")
        @DisplayName("status를 지정하면 그 상태의 거래만 반환한다")
        void filtersByStatus(DealStatus target) throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            for (DealStatus dealStatus : DealStatus.values()) {
                if (dealStatus == DealStatus.ESTIMATE_VIEWED) {
                    continue;
                }
                saveDealSentAt(businessId, dealStatus.name(), dealStatus, sentAt);
            }

            mockMvc.perform(get(PATH).param("status", target.name()).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCount").value(1))
                    .andExpect(jsonPath("$.items[0].status").value(target.name()));
        }

        @Test
        @DisplayName("거래 상태, 고객명, 거래명, 견적서 총금액을 반환한다")
        void returnsCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate sentDate = YearMonth.now(clock).atDay(5);
            Long dealId = saveDealSentAt(businessId, "욕실 실리콘 재시공", DealStatus.ESTIMATE_SENT, sentDate.atTime(9, 0), "김고객", 160_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.items[0].dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.items[0].status").value("ESTIMATE_SENT"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].name").value("욕실 실리콘 재시공"))
                    .andExpect(jsonPath("$.items[0].totalAmount").value(160_000));
        }

        @Test
        @DisplayName("최근 수정한 거래부터 정렬하고 수정 시각이 같으면 거래 ID가 큰 순서로 정렬한다")
        void sortsByUpdatedAtDescendingThenDealIdDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            Long oldest = saveDealSentAt(businessId, "가장 오래됨", DealStatus.ESTIMATE_SENT, sentAt);
            Long newest = saveDealSentAt(businessId, "가장 최근", DealStatus.ESTIMATE_SENT, sentAt);
            Long tieLow = saveDealSentAt(businessId, "동시 수정 1", DealStatus.ESTIMATE_SENT, sentAt);
            Long tieHigh = saveDealSentAt(businessId, "동시 수정 2", DealStatus.ESTIMATE_SENT, sentAt);

            entityManager.flush();

            changeUpdatedAt(oldest, LocalDateTime.of(2026, 12, 1, 9, 0));
            changeUpdatedAt(newest, LocalDateTime.of(2026, 12, 20, 9, 0));
            changeUpdatedAt(tieLow, LocalDateTime.of(2026, 12, 10, 9, 0));
            changeUpdatedAt(tieHigh, LocalDateTime.of(2026, 12, 10, 9, 0));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(newest.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(tieHigh.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(tieLow.toString()))
                    .andExpect(jsonPath("$.items[3].dealId").value(oldest.toString()));
        }

        @Test
        @DisplayName("한 달 치를 페이지로 나누지 않고 모두 반환한다")
        void returnsWholeMonthWithoutPaging() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            for (int i = 0; i < 25; i++) {
                saveDealSentAt(businessId, "거래" + i, DealStatus.ESTIMATE_SENT, sentAt);
            }

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(25))
                    .andExpect(jsonPath("$.totalCount").value(25));
        }

        @Test
        @DisplayName("로그인한 회원의 거래만 반환한다")
        void returnsDealsOfLoginMemberOnly() throws Exception {
            Long businessId = saveBusiness(1L);
            Long otherBusinessId = saveBusiness(2L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            saveDealSentAt(businessId, "내 거래", DealStatus.ESTIMATE_SENT, sentAt);
            saveDealSentAt(otherBusinessId, "남의 거래", DealStatus.ESTIMATE_SENT, sentAt);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("내 거래"));
        }
    }

    @Nested
    @DisplayName("견적 확정 목록 조회 (GET /api/v1/deals/estimate-confirmed)")
    class GetEstimateConfirmedDeals {

        private static final String PATH = "/api/v1/deals/estimate-confirmed";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(get(PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("거래가 없으면 빈 목록과 totalCount 0을 반환한다")
        void returnsEmptyListWithoutDeals() throws Exception {
            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        @DisplayName("로그인한 회원의 견적 확정 거래만 반환한다")
        void returnsEstimateConfirmedDealsOfLoginMemberOnly() throws Exception {
            Long businessId = saveBusiness(1L);
            Long otherBusinessId = saveBusiness(2L);
            LocalDateTime scheduledAt = LocalDateTime.of(2026, 12, 28, 9, 0);
            saveDealScheduledAt(businessId, "내 견적 확정", DealStatus.ESTIMATE_CONFIRMED, scheduledAt);
            saveDealScheduledAt(businessId, "보냄", DealStatus.ESTIMATE_SENT, scheduledAt);
            saveDealScheduledAt(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, scheduledAt);
            saveDealScheduledAt(otherBusinessId, "남의 견적 확정", DealStatus.ESTIMATE_CONFIRMED, scheduledAt);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("내 견적 확정"))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("작업 예정일이 빠른 순으로 정렬하고 일정 미정은 마지막에 두며 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByWorkScheduleWithUnsetLastThenDealIdDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            Long later = saveDealScheduledAt(businessId, "늦음", DealStatus.ESTIMATE_CONFIRMED, LocalDateTime.of(2026, 12, 29, 14, 0));
            Long unsetLow = saveDealScheduledAt(businessId, "미정 1", DealStatus.ESTIMATE_CONFIRMED, null);
            Long earlier = saveDealScheduledAt(businessId, "빠름", DealStatus.ESTIMATE_CONFIRMED, LocalDateTime.of(2026, 12, 28, 9, 0));
            Long unsetHigh = saveDealScheduledAt(businessId, "미정 2", DealStatus.ESTIMATE_CONFIRMED, null);
            Long tieLow = saveDealScheduledAt(businessId, "동시 1", DealStatus.ESTIMATE_CONFIRMED, LocalDateTime.of(2026, 12, 29, 14, 0));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(earlier.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(tieLow.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(later.toString()))
                    .andExpect(jsonPath("$.items[3].dealId").value(unsetHigh.toString()))
                    .andExpect(jsonPath("$.items[4].dealId").value(unsetLow.toString()));
        }

        @Test
        @DisplayName("거래명, 고객명, 한국 시간 작업 예정 일시와 요일을 반환하고 일정 미정이면 작업 예정 일시와 요일을 생략한다")
        void returnsCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            Long scheduled = saveDealScheduledAt(businessId, "에어컨 1대 청소", DealStatus.ESTIMATE_CONFIRMED,
                    LocalDateTime.of(2026, 12, 28, 9, 0), "김고객");
            Long unset = saveDealScheduledAt(businessId, "에어컨 세척", DealStatus.ESTIMATE_CONFIRMED, null, "김고객");

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(scheduled.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("에어컨 1대 청소"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].workScheduledAt").value("2026-12-28T09:00:00+09:00"))
                    .andExpect(jsonPath("$.items[0].workScheduledDayOfWeek").value("MONDAY"))
                    .andExpect(jsonPath("$.items[1].dealId").value(unset.toString()))
                    .andExpect(jsonPath("$.items[1].workScheduledAt").doesNotExist())
                    .andExpect(jsonPath("$.items[1].workScheduledDayOfWeek").doesNotExist());
        }

        @Test
        @DisplayName("totalCount는 홈 요약의 견적 확정 건수와 같다")
        void matchesSummaryCount() throws Exception {
            Long businessId = saveBusiness(1L);
            saveDealScheduledAt(businessId, "거래 1", DealStatus.ESTIMATE_CONFIRMED, null);
            saveDealScheduledAt(businessId, "거래 2", DealStatus.ESTIMATE_CONFIRMED, null);
            saveDealScheduledAt(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, null);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.totalCount").value(2));
            mockMvc.perform(get("/api/v1/deals/summary").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.estimateConfirmedCount").value(2));
        }
    }

    @Nested
    @DisplayName("작업 중 목록 조회 (GET /api/v1/deals/work-in-progress)")
    class GetWorkInProgressDeals {

        private static final String PATH = "/api/v1/deals/work-in-progress";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(get(PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("거래가 없으면 빈 목록과 totalCount 0을 반환한다")
        void returnsEmptyListWithoutDeals() throws Exception {
            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        @DisplayName("로그인한 회원의 작업 중 거래만 반환한다")
        void returnsWorkInProgressDealsOfLoginMemberOnly() throws Exception {
            Long businessId = saveBusiness(1L);
            Long otherBusinessId = saveBusiness(2L);
            LocalDateTime scheduledAt = LocalDateTime.of(2026, 12, 28, 10, 0);
            saveDealScheduledAt(businessId, "내 작업 중", DealStatus.WORK_IN_PROGRESS, scheduledAt);
            saveDealScheduledAt(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, scheduledAt);
            saveDealScheduledAt(businessId, "작업 완료", DealStatus.WORK_COMPLETED, scheduledAt);
            saveDealScheduledAt(otherBusinessId, "남의 작업 중", DealStatus.WORK_IN_PROGRESS, scheduledAt);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("내 작업 중"))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("작업 예정일이 빠른 순으로 정렬하고 일정 미정은 마지막에 두며 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByWorkScheduleWithUnsetLastThenDealIdDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            Long later = saveDealScheduledAt(businessId, "늦음", DealStatus.WORK_IN_PROGRESS, LocalDateTime.of(2026, 12, 29, 15, 0));
            Long unsetLow = saveDealScheduledAt(businessId, "미정 1", DealStatus.WORK_IN_PROGRESS, null);
            Long earlier = saveDealScheduledAt(businessId, "빠름", DealStatus.WORK_IN_PROGRESS, LocalDateTime.of(2026, 12, 28, 10, 0));
            Long unsetHigh = saveDealScheduledAt(businessId, "미정 2", DealStatus.WORK_IN_PROGRESS, null);
            Long tieLow = saveDealScheduledAt(businessId, "동시 1", DealStatus.WORK_IN_PROGRESS, LocalDateTime.of(2026, 12, 29, 15, 0));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(earlier.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(tieLow.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(later.toString()))
                    .andExpect(jsonPath("$.items[3].dealId").value(unsetHigh.toString()))
                    .andExpect(jsonPath("$.items[4].dealId").value(unsetLow.toString()));
        }

        @Test
        @DisplayName("거래명, 고객명, 한국 시간 작업 예정 일시를 반환하고 일정 미정이면 작업 예정 일시를 생략하며 요일은 보내지 않는다")
        void returnsCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            Long scheduled = saveDealScheduledAt(businessId, "에어컨 청소", DealStatus.WORK_IN_PROGRESS,
                    LocalDateTime.of(2026, 12, 28, 10, 0), "김고객");
            Long unset = saveDealScheduledAt(businessId, "주방 수리", DealStatus.WORK_IN_PROGRESS, null, "김고객");

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(scheduled.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("에어컨 청소"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].workScheduledAt").value("2026-12-28T10:00:00+09:00"))
                    .andExpect(jsonPath("$.items[0].workScheduledDayOfWeek").doesNotExist())
                    .andExpect(jsonPath("$.items[1].dealId").value(unset.toString()))
                    .andExpect(jsonPath("$.items[1].workScheduledAt").doesNotExist());
        }

        @Test
        @DisplayName("totalCount는 홈 요약의 작업 중 건수와 같다")
        void matchesSummaryCount() throws Exception {
            Long businessId = saveBusiness(1L);
            saveDealScheduledAt(businessId, "거래 1", DealStatus.WORK_IN_PROGRESS, null);
            saveDealScheduledAt(businessId, "거래 2", DealStatus.WORK_IN_PROGRESS, null);
            saveDealScheduledAt(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, null);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.totalCount").value(2));
            mockMvc.perform(get("/api/v1/deals/summary").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.workInProgressCount").value(2));
        }
    }

    private Long saveBusiness(Long memberId) {
        return businessRepository.save(Business.create(memberId)).getBusinessId();
    }

    private void saveDeal(Long businessId, DealStatus status, LocalDateTime scheduledAt, LocalDate paymentDueDate) {
        dealRepository.save(DealFixture.deal(businessId, status, scheduledAt, paymentDueDate));
    }

    private Long saveDealSentAt(Long businessId, String name, DealStatus status, LocalDateTime sentAt) {
        return saveDealSentAt(businessId, name, status, sentAt, "고객", 100_000);
    }

    private Long saveDealSentAt(
            Long businessId,
            String name,
            DealStatus status,
            LocalDateTime sentAt,
            String customerName,
            long totalAmount
    ) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, null, null));
        Estimate estimate = estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), customerName, totalAmount));
        estimateSendHistoryRepository.save(EstimateFixture.sendHistory(estimate.getEstimateId(), sentAt));
        return deal.getDealId();
    }

    private void sendAgain(Long dealId, LocalDateTime sentAt) {
        Estimate estimate = estimateRepository.findAll().stream()
                .filter(found -> found.getDealId().equals(dealId))
                .findFirst()
                .orElseThrow();
        estimateSendHistoryRepository.save(EstimateFixture.sendHistory(estimate.getEstimateId(), sentAt));
    }

    private void changeUpdatedAt(Long dealId, LocalDateTime updatedAt) {
        entityManager.createNativeQuery("update deal set updated_at = ?1 where deal_id = ?2")
                .setParameter(1, updatedAt)
                .setParameter(2, dealId)
                .executeUpdate();
    }

    private Long saveDealScheduledAt(Long businessId, String name, DealStatus status, LocalDateTime scheduledAt) {
        return saveDealScheduledAt(businessId, name, status, scheduledAt, "고객");
    }

    private Long saveDealScheduledAt(
            Long businessId,
            String name,
            DealStatus status,
            LocalDateTime scheduledAt,
            String customerName
    ) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, scheduledAt, null));
        estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), customerName, 100_000));
        return deal.getDealId();
    }
}
