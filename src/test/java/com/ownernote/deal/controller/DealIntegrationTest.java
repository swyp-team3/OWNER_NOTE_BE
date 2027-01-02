package com.ownernote.deal.controller;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.estimate.repository.EstimateSendHistoryRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.repository.InvoiceRepository;
import com.ownernote.payment.domain.Payment;
import com.ownernote.payment.domain.PaymentMethod;
import com.ownernote.payment.repository.PaymentRepository;
import com.ownernote.support.DealFixture;
import com.ownernote.support.EstimateFixture;
import com.ownernote.support.InvoiceFixture;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
    private PaymentRepository paymentRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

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
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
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
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, today, null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, today.plusDays(1), null);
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
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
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
                saveDealSentAt(businessId, dealStatus.name(), dealStatus, sentAt);
            }

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalCount").value(DealStatus.values().length));
        }

        @ParameterizedTest
        @EnumSource(DealStatus.class)
        @DisplayName("status를 지정하면 그 상태의 거래만 반환한다")
        void filtersByStatus(DealStatus target) throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            for (DealStatus dealStatus : DealStatus.values()) {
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
        @DisplayName("상태가 최근에 바뀐 거래부터 정렬한다")
        void sortsByStatusChangedAtDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            Long oldest = saveDealStatusChangedAt(businessId, "가장 오래됨", sentAt, LocalDateTime.of(2026, 12, 1, 9, 0));
            Long newest = saveDealStatusChangedAt(businessId, "가장 최근", sentAt, LocalDateTime.of(2026, 12, 20, 9, 0));
            Long middle = saveDealStatusChangedAt(businessId, "중간", sentAt, LocalDateTime.of(2026, 12, 10, 9, 0));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(newest.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(middle.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(oldest.toString()));
        }

        @Test
        @DisplayName("상태가 그대로인 수정은 정렬 순서에 영향을 주지 않는다")
        void ignoresChangesThatKeepStatus() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            Long older = saveDealStatusChangedAt(businessId, "상태가 먼저 바뀜", sentAt, LocalDateTime.of(2026, 12, 1, 9, 0));
            Long newer = saveDealStatusChangedAt(businessId, "상태가 나중에 바뀜", sentAt, LocalDateTime.of(2026, 12, 20, 9, 0));
            entityManager.flush();
            changeUpdatedAt(older, LocalDateTime.of(2026, 12, 25, 9, 0));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(newer.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(older.toString()));
        }

        @Test
        @DisplayName("statusChangedAt으로 현재 상태로 바뀐 시각을 한국 시간 오프셋과 함께 반환한다")
        void returnsStatusChangedAtWithOffset() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDateTime sentAt = YearMonth.now(clock).atDay(1).atTime(9, 0);
            saveDealStatusChangedAt(businessId, "거래", sentAt, LocalDateTime.of(2026, 12, 15, 23, 30));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].statusChangedAt").value("2026-12-15T23:30:00+09:00"));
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
            LocalDate scheduledDate = LocalDate.of(2026, 12, 28);
            saveDealScheduled(businessId, "내 견적 확정", DealStatus.ESTIMATE_CONFIRMED, scheduledDate);
            saveDealScheduled(businessId, "보냄", DealStatus.ESTIMATE_SENT, scheduledDate);
            saveDealScheduled(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, scheduledDate);
            saveDealScheduled(otherBusinessId, "남의 견적 확정", DealStatus.ESTIMATE_CONFIRMED, scheduledDate);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("내 견적 확정"))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("작업 예정일이 빠른 순으로 정렬하고 일정 미정은 마지막에 두며 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByWorkScheduleWithUnsetLastThenDealIdDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            Long later = saveDealScheduled(businessId, "늦음", DealStatus.ESTIMATE_CONFIRMED, LocalDate.of(2026, 12, 29));
            Long unsetLow = saveDealScheduled(businessId, "미정 1", DealStatus.ESTIMATE_CONFIRMED, null);
            Long earlier = saveDealScheduled(businessId, "빠름", DealStatus.ESTIMATE_CONFIRMED, LocalDate.of(2026, 12, 28));
            Long unsetHigh = saveDealScheduled(businessId, "미정 2", DealStatus.ESTIMATE_CONFIRMED, null);
            Long tieLow = saveDealScheduled(businessId, "동시 1", DealStatus.ESTIMATE_CONFIRMED, LocalDate.of(2026, 12, 29));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(earlier.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(tieLow.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(later.toString()))
                    .andExpect(jsonPath("$.items[3].dealId").value(unsetHigh.toString()))
                    .andExpect(jsonPath("$.items[4].dealId").value(unsetLow.toString()));
        }

        @Test
        @DisplayName("거래명, 고객명, 작업 예정일과 요일을 반환하고 일정 미정이면 작업 예정일과 요일을 생략한다")
        void returnsCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            Long scheduled = saveDealScheduled(businessId, "에어컨 1대 청소", DealStatus.ESTIMATE_CONFIRMED,
                    LocalDate.of(2026, 12, 28), "김고객");
            Long unset = saveDealScheduled(businessId, "에어컨 세척", DealStatus.ESTIMATE_CONFIRMED, null, "김고객");

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(scheduled.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("에어컨 1대 청소"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].workScheduledDate").value("2026-12-28"))
                    .andExpect(jsonPath("$.items[0].workScheduledDayOfWeek").value("MONDAY"))
                    .andExpect(jsonPath("$.items[1].dealId").value(unset.toString()))
                    .andExpect(jsonPath("$.items[1].workScheduledDate").doesNotExist())
                    .andExpect(jsonPath("$.items[1].workScheduledDayOfWeek").doesNotExist());
        }

        @Test
        @DisplayName("totalCount는 홈 요약의 견적 확정 건수와 같다")
        void matchesSummaryCount() throws Exception {
            Long businessId = saveBusiness(1L);
            saveDealScheduled(businessId, "거래 1", DealStatus.ESTIMATE_CONFIRMED, null);
            saveDealScheduled(businessId, "거래 2", DealStatus.ESTIMATE_CONFIRMED, null);
            saveDealScheduled(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, null);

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
            LocalDate scheduledDate = LocalDate.of(2026, 12, 28);
            saveDealScheduled(businessId, "내 작업 중", DealStatus.WORK_IN_PROGRESS, scheduledDate);
            saveDealScheduled(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, scheduledDate);
            saveDealScheduled(businessId, "작업 완료", DealStatus.WORK_COMPLETED, scheduledDate);
            saveDealScheduled(otherBusinessId, "남의 작업 중", DealStatus.WORK_IN_PROGRESS, scheduledDate);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].name").value("내 작업 중"))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("작업 예정일이 빠른 순으로 정렬하고 일정 미정은 마지막에 두며 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByWorkScheduleWithUnsetLastThenDealIdDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            Long later = saveDealScheduled(businessId, "늦음", DealStatus.WORK_IN_PROGRESS, LocalDate.of(2026, 12, 29));
            Long unsetLow = saveDealScheduled(businessId, "미정 1", DealStatus.WORK_IN_PROGRESS, null);
            Long earlier = saveDealScheduled(businessId, "빠름", DealStatus.WORK_IN_PROGRESS, LocalDate.of(2026, 12, 28));
            Long unsetHigh = saveDealScheduled(businessId, "미정 2", DealStatus.WORK_IN_PROGRESS, null);
            Long tieLow = saveDealScheduled(businessId, "동시 1", DealStatus.WORK_IN_PROGRESS, LocalDate.of(2026, 12, 29));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(earlier.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(tieLow.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(later.toString()))
                    .andExpect(jsonPath("$.items[3].dealId").value(unsetHigh.toString()))
                    .andExpect(jsonPath("$.items[4].dealId").value(unsetLow.toString()));
        }

        @Test
        @DisplayName("거래명, 고객명, 작업 예정일을 반환하고 일정 미정이면 작업 예정일을 생략하며 요일은 보내지 않는다")
        void returnsCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            Long scheduled = saveDealScheduled(businessId, "에어컨 청소", DealStatus.WORK_IN_PROGRESS,
                    LocalDate.of(2026, 12, 28), "김고객");
            Long unset = saveDealScheduled(businessId, "주방 수리", DealStatus.WORK_IN_PROGRESS, null, "김고객");

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(scheduled.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("에어컨 청소"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].workScheduledDate").value("2026-12-28"))
                    .andExpect(jsonPath("$.items[0].workScheduledDayOfWeek").doesNotExist())
                    .andExpect(jsonPath("$.items[1].dealId").value(unset.toString()))
                    .andExpect(jsonPath("$.items[1].workScheduledDate").doesNotExist());
        }

        @Test
        @DisplayName("totalCount는 홈 요약의 작업 중 건수와 같다")
        void matchesSummaryCount() throws Exception {
            Long businessId = saveBusiness(1L);
            saveDealScheduled(businessId, "거래 1", DealStatus.WORK_IN_PROGRESS, null);
            saveDealScheduled(businessId, "거래 2", DealStatus.WORK_IN_PROGRESS, null);
            saveDealScheduled(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, null);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.totalCount").value(2));
            mockMvc.perform(get("/api/v1/deals/summary").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.workInProgressCount").value(2));
        }
    }

    @Nested
    @DisplayName("작업 완료 목록 조회 (GET /api/v1/deals/work-completed-unpaid)")
    class GetWorkCompletedUnpaidDeals {

        private static final String PATH = "/api/v1/deals/work-completed-unpaid";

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
        @DisplayName("로그인한 회원의 작업 완료와 청구·입금 대기 거래만 반환한다")
        void returnsWorkCompletedAndPaymentPendingDealsOfLoginMemberOnly() throws Exception {
            Long businessId = saveBusiness(1L);
            Long otherBusinessId = saveBusiness(2L);
            saveUnpaidDeal(businessId, "작업 완료", DealStatus.WORK_COMPLETED, null, 100_000);
            saveUnpaidDeal(businessId, "입금 대기", DealStatus.PAYMENT_PENDING, null, 100_000);
            saveUnpaidDeal(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, null, 100_000);
            saveUnpaidDeal(businessId, "입금 완료", DealStatus.PAYMENT_COMPLETED, null, 100_000);
            saveUnpaidDeal(otherBusinessId, "남의 거래", DealStatus.PAYMENT_PENDING, null, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(2))
                    .andExpect(jsonPath("$.items[*].name", containsInAnyOrder("작업 완료", "입금 대기")))
                    .andExpect(jsonPath("$.totalCount").value(2));
        }

        @Test
        @DisplayName("입금 예정일이 있는 거래를 상태와 관계없이 예정일이 빠른 순으로, 예정일이 없는 거래를 그 뒤에 두고 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByDueDateRegardlessOfStatusThenUndated() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            Long late = saveUnpaidDeal(businessId, "늦음", DealStatus.PAYMENT_PENDING, today.plusDays(5), 100_000);
            Long undecidedLow = saveUnpaidDeal(businessId, "미정 1", DealStatus.PAYMENT_PENDING, null, 100_000);
            Long early = saveUnpaidDeal(businessId, "빠름", DealStatus.PAYMENT_PENDING, today.plusDays(1), 100_000);
            Long workCompletedDated = saveUnpaidDeal(businessId, "작업 완료 1", DealStatus.WORK_COMPLETED, today.minusDays(10), 100_000);
            Long undecidedHigh = saveUnpaidDeal(businessId, "미정 2", DealStatus.PAYMENT_PENDING, null, 100_000);
            Long tie = saveUnpaidDeal(businessId, "동일 날짜", DealStatus.PAYMENT_PENDING, today.plusDays(1), 100_000);
            Long workCompletedUndated = saveUnpaidDeal(businessId, "작업 완료 2", DealStatus.WORK_COMPLETED, null, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(workCompletedDated.toString()))
                    .andExpect(jsonPath("$.items[1].dealId").value(tie.toString()))
                    .andExpect(jsonPath("$.items[2].dealId").value(early.toString()))
                    .andExpect(jsonPath("$.items[3].dealId").value(late.toString()))
                    .andExpect(jsonPath("$.items[4].dealId").value(workCompletedUndated.toString()))
                    .andExpect(jsonPath("$.items[5].dealId").value(undecidedHigh.toString()))
                    .andExpect(jsonPath("$.items[6].dealId").value(undecidedLow.toString()));
        }

        @Test
        @DisplayName("입금 예정일이 있는 입금 대기 거래는 예정일과 한국 날짜 기준 dDay를 반환한다")
        void returnsDueDateAndDDayOfPaymentPendingDeal() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            saveUnpaidDeal(businessId, "연체", DealStatus.PAYMENT_PENDING, today.minusDays(2), 100_000);
            saveUnpaidDeal(businessId, "오늘", DealStatus.PAYMENT_PENDING, today, 100_000);
            saveUnpaidDeal(businessId, "3일 뒤", DealStatus.PAYMENT_PENDING, today.plusDays(3), 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].name").value("연체"))
                    .andExpect(jsonPath("$.items[0].paymentDueDate").value(today.minusDays(2).toString()))
                    .andExpect(jsonPath("$.items[0].dDay").value(-2))
                    .andExpect(jsonPath("$.items[0].paymentDueDateUndecided").value(false))
                    .andExpect(jsonPath("$.items[1].dDay").value(0))
                    .andExpect(jsonPath("$.items[2].paymentDueDate").value(today.plusDays(3).toString()))
                    .andExpect(jsonPath("$.items[2].dDay").value(3));
        }

        @Test
        @DisplayName("예정일이 없는 거래만 예정일 미정이며 예정일과 dDay를 생략하고 청구 전이어도 예정일이 있으면 미정이 아니다")
        void returnsUndecidedOnlyWhenDueDateIsMissing() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            saveUnpaidDeal(businessId, "예정일 있는 작업 완료", DealStatus.WORK_COMPLETED, today.plusDays(3), 100_000);
            saveUnpaidDeal(businessId, "예정일 없는 작업 완료", DealStatus.WORK_COMPLETED, null, 100_000);
            saveUnpaidDeal(businessId, "예정일 없는 입금 대기", DealStatus.PAYMENT_PENDING, null, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].name").value("예정일 있는 작업 완료"))
                    .andExpect(jsonPath("$.items[0].status").value("WORK_COMPLETED"))
                    .andExpect(jsonPath("$.items[0].paymentDueDateUndecided").value(false))
                    .andExpect(jsonPath("$.items[0].paymentDueDate").value(today.plusDays(3).toString()))
                    .andExpect(jsonPath("$.items[0].dDay").value(3))
                    .andExpect(jsonPath("$.items[1].name").value("예정일 없는 입금 대기"))
                    .andExpect(jsonPath("$.items[1].paymentDueDateUndecided").value(true))
                    .andExpect(jsonPath("$.items[1].paymentDueDate").doesNotExist())
                    .andExpect(jsonPath("$.items[1].dDay").doesNotExist())
                    .andExpect(jsonPath("$.items[2].name").value("예정일 없는 작업 완료"))
                    .andExpect(jsonPath("$.items[2].paymentDueDateUndecided").value(true))
                    .andExpect(jsonPath("$.items[2].paymentDueDate").doesNotExist())
                    .andExpect(jsonPath("$.items[2].dDay").doesNotExist());
        }

        @Test
        @DisplayName("거래명, 고객명, 상태를 반환한다")
        void returnsCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            Long dealId = saveUnpaidDeal(businessId, "보일러 점검", DealStatus.WORK_COMPLETED, null, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("보일러 점검"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].status").value("WORK_COMPLETED"));
        }

        @Test
        @DisplayName("입금이 없으면 남은 돈은 견적서 합계와 같다")
        void remainingAmountEqualsEstimateTotalWithoutPayments() throws Exception {
            Long businessId = saveBusiness(1L);
            saveUnpaidDeal(businessId, "거래", DealStatus.WORK_COMPLETED, null, 300_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].remainingAmount").value(300_000));
        }

        @Test
        @DisplayName("남은 돈은 견적서 합계에 추가 금액을 더하고 차감 금액과 이미 받은 돈을 뺀다")
        void remainingAmountAppliesAdjustmentsAndPayments() throws Exception {
            Long businessId = saveBusiness(1L);
            Long dealId = saveUnpaidDeal(businessId, "거래", DealStatus.PAYMENT_PENDING, null, 300_000);
            Long otherDealId = saveUnpaidDeal(businessId, "다른 거래", DealStatus.PAYMENT_PENDING, null, 300_000);
            invoiceRepository.save(InvoiceFixture.invoice(dealId, InvoiceFixture.addition(30_000), InvoiceFixture.deduction(10_000)));
            paymentRepository.save(Payment.create(dealId, new Money(100_000), LocalDate.now(clock), PaymentMethod.CASH));
            paymentRepository.save(Payment.create(dealId, new Money(50_000), LocalDate.now(clock), PaymentMethod.CASH));
            paymentRepository.save(Payment.create(otherDealId, new Money(20_000), LocalDate.now(clock), PaymentMethod.CASH));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(otherDealId.toString()))
                    .andExpect(jsonPath("$.items[0].remainingAmount").value(280_000))
                    .andExpect(jsonPath("$.items[1].dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.items[1].remainingAmount").value(170_000));
        }

        @Test
        @DisplayName("totalCount는 홈 요약의 작업 완료 건수와 같다")
        void matchesSummaryCount() throws Exception {
            Long businessId = saveBusiness(1L);
            saveUnpaidDeal(businessId, "작업 완료", DealStatus.WORK_COMPLETED, null, 100_000);
            saveUnpaidDeal(businessId, "입금 대기", DealStatus.PAYMENT_PENDING, null, 100_000);
            saveUnpaidDeal(businessId, "입금 완료", DealStatus.PAYMENT_COMPLETED, null, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.totalCount").value(2));
            mockMvc.perform(get("/api/v1/deals/summary").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.workCompletedOrPaymentPendingCount").value(2));
        }
    }

    @Nested
    @DisplayName("작업 확정 (POST /api/v1/deals/{dealId}/work/confirm)")
    class ConfirmWork {

        private static final String PATH = "/api/v1/deals/{dealId}/work/confirm";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(post(PATH, 1L))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("견적 확정 거래를 작업 중으로 바꾸고 작업 확정 일시를 반환한다")
        void confirmsWorkAndReturnsConfirmedAt() throws Exception {
            Long dealId = saveUnpaidDeal(saveBusiness(1L), "보일러 점검", DealStatus.ESTIMATE_CONFIRMED, null, 300_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.status").value("WORK_IN_PROGRESS"))
                    .andExpect(jsonPath("$.workConfirmedAt").value(endsWith("+09:00")))
                    .andExpect(jsonPath("$.receivedAmount").doesNotExist())
                    .andExpect(jsonPath("$.remainingAmount").doesNotExist());

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
            assertThat(deal.getConfirmedAt()).isNotNull();
        }

        @Test
        @DisplayName("견적 확정 상태가 아닌 거래는 409 INVALID_DEAL_STATUS를 반환하고 상태를 바꾸지 않는다")
        void rejectsDealNotEstimateConfirmed() throws Exception {
            Long dealId = saveUnpaidDeal(saveBusiness(1L), "이미 작업 중", DealStatus.WORK_IN_PROGRESS, null, 300_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus())
                    .isEqualTo(DealStatus.WORK_IN_PROGRESS);
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환한다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveUnpaidDeal(saveBusiness(2L), "남의 거래", DealStatus.ESTIMATE_CONFIRMED, null, 300_000);

            mockMvc.perform(post(PATH, othersDealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(post(PATH, 999_999L).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

            assertThat(dealRepository.findById(othersDealId).orElseThrow().getStatus())
                    .isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
        }

        @Test
        @DisplayName("거래 ID가 숫자가 아니면 400 VALIDATION_FAILED를 반환하고 dealId 오류를 알려준다")
        void rejectsNonNumericDealId() throws Exception {
            mockMvc.perform(post(PATH, "abc").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }

        @Test
        @DisplayName("전액을 먼저 받은 거래도 작업 중으로 바꾸고 입금 완료로 바꾸지 않는다")
        void keepsWorkInProgressEvenIfFullyPaidBeforeConfirm() throws Exception {
            Long dealId = saveUnpaidDeal(saveBusiness(1L), "선입금 거래", DealStatus.ESTIMATE_CONFIRMED, null, 300_000);
            paymentRepository.save(Payment.create(dealId, new Money(300_000), LocalDate.now(clock), PaymentMethod.CASH));

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("WORK_IN_PROGRESS"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
        }
    }

    @Nested
    @DisplayName("작업 완료 (POST /api/v1/deals/{dealId}/work/complete)")
    class CompleteWork {

        private static final String PATH = "/api/v1/deals/{dealId}/work/complete";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(post(PATH, 1L))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("받을 돈이 남은 작업 중 거래는 본문 없이 작업 완료로 바꾸고 받은 돈과 받을 돈을 반환한다")
        void completesWorkWhenMoneyRemains() throws Exception {
            Long dealId = saveUnpaidDeal(saveBusiness(1L), "보일러 점검", DealStatus.WORK_IN_PROGRESS, null, 300_000);
            paymentRepository.save(Payment.create(dealId, new Money(100_000), LocalDate.now(clock), PaymentMethod.CASH));

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.status").value("WORK_COMPLETED"))
                    .andExpect(jsonPath("$.workConfirmedAt").value(endsWith("+09:00")))
                    .andExpect(jsonPath("$.workCompletedAt").value(endsWith("+09:00")))
                    .andExpect(jsonPath("$.receivedAmount").value(100_000))
                    .andExpect(jsonPath("$.remainingAmount").value(200_000))
                    .andExpect(jsonPath("$.invoiceAction").doesNotExist());

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(deal.getCompletedAt()).isNotNull();
            assertThat(deal.getInvoiceAction()).isNull();
        }

        @Test
        @DisplayName("작업 완료 전에 전액을 받은 거래는 작업 완료하면 바로 입금 완료가 된다")
        void completesPaymentWhenFullyPaid() throws Exception {
            Long dealId = saveUnpaidDeal(saveBusiness(1L), "선입금 거래", DealStatus.WORK_IN_PROGRESS, null, 300_000);
            paymentRepository.save(Payment.create(dealId, new Money(100_000), LocalDate.now(clock), PaymentMethod.CASH));
            paymentRepository.save(Payment.create(dealId, new Money(200_000), LocalDate.now(clock), PaymentMethod.BANK_TRANSFER));

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PAYMENT_COMPLETED"))
                    .andExpect(jsonPath("$.workCompletedAt").value(endsWith("+09:00")))
                    .andExpect(jsonPath("$.receivedAmount").value(300_000))
                    .andExpect(jsonPath("$.remainingAmount").value(0));

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getCompletedAt()).isNotNull();
        }

        @Test
        @DisplayName("작업 일정이 없는 거래도 작업 완료할 수 있다")
        void completesWorkWithoutSchedule() throws Exception {
            Long dealId = saveDealScheduled(saveBusiness(1L), "일정 없는 거래", DealStatus.WORK_IN_PROGRESS, null);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("WORK_COMPLETED"));
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 받을 돈 계산에 쓰지 않는다")
        void ignoresCanceledEstimate() throws Exception {
            Long dealId = saveUnpaidDeal(saveBusiness(1L), "수정한 거래", DealStatus.WORK_IN_PROGRESS, null, 300_000);
            estimateRepository.save(EstimateFixture.canceledEstimate(dealId, "김고객", 999_000));

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.remainingAmount").value(300_000));
        }

        @Test
        @DisplayName("작업 중이 아닌 거래는 409 INVALID_DEAL_STATUS를 반환하고 상태를 바꾸지 않는다")
        void rejectsDealNotInProgress() throws Exception {
            Long businessId = saveBusiness(1L);
            Long confirmedId = saveUnpaidDeal(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, null, 300_000);
            Long completedId = saveUnpaidDeal(businessId, "이미 완료", DealStatus.WORK_COMPLETED, null, 300_000);

            for (Long dealId : new Long[] {confirmedId, completedId}) {
                mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                        .andExpect(status().isConflict())
                        .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
            }

            assertThat(dealRepository.findById(confirmedId).orElseThrow().getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
            assertThat(dealRepository.findById(completedId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환한다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveUnpaidDeal(saveBusiness(2L), "남의 거래", DealStatus.WORK_IN_PROGRESS, null, 300_000);

            mockMvc.perform(post(PATH, othersDealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(post(PATH, 999_999L).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound());

            assertThat(dealRepository.findById(othersDealId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
        }

        @Test
        @DisplayName("거래 ID가 숫자가 아니면 400 VALIDATION_FAILED를 반환한다")
        void rejectsNonNumericDealId() throws Exception {
            mockMvc.perform(post(PATH, "abc").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }
    }

    @Nested
    @DisplayName("작업 일정 변경 (PATCH /api/v1/deals/{dealId}/work-schedule)")
    class ChangeWorkSchedule {

        private static final String PATH = "/api/v1/deals/{dealId}/work-schedule";
        private static final String BODY = "{\"workScheduledDate\": \"2026-12-28\"}";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(patch(PATH, 1L).contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("일정이 없는 견적 확정 거래에 작업 예정일을 저장하고 날짜로 반환한다")
        void setsScheduleDate() throws Exception {
            Long dealId = saveDealScheduled(saveBusiness(1L), "일정 없는 거래", DealStatus.ESTIMATE_CONFIRMED, null);

            mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(BODY))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.workScheduledDate").value("2026-12-28"))
                    .andExpect(jsonPath("$.estimateId").doesNotExist());

            assertThat(dealRepository.findById(dealId).orElseThrow().getScheduledDate())
                    .isEqualTo(LocalDate.of(2026, 12, 28));
        }

        @Test
        @DisplayName("일정이 없는 작업 중 거래도 일정을 정하고 거래 상태는 유지한다")
        void setsScheduleOfWorkInProgressDeal() throws Exception {
            Long dealId = saveDealScheduled(saveBusiness(1L), "작업 중 거래", DealStatus.WORK_IN_PROGRESS, null);

            mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isOk());

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getScheduledDate()).isEqualTo(LocalDate.of(2026, 12, 28));
            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
        }

        @Test
        @DisplayName("이미 일정이 있는 거래는 409 WORK_SCHEDULE_ALREADY_SET을 반환하고 기존 일정을 유지한다")
        void rejectsDealWithSchedule() throws Exception {
            LocalDate before = LocalDate.of(2026, 12, 20);
            Long dealId = saveDealScheduled(saveBusiness(1L), "일정 있는 거래", DealStatus.ESTIMATE_CONFIRMED, before);

            mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("WORK_SCHEDULE_ALREADY_SET"))
                    .andExpect(jsonPath("$.error.message").value("이미 작업 일정이 있어요. 한 번 정한 일정은 바꿀 수 없어요."));

            assertThat(dealRepository.findById(dealId).orElseThrow().getScheduledDate()).isEqualTo(before);
        }

        @Test
        @DisplayName("견적서는 고객에게 제시한 당시 내용 그대로 두고 바꾸지 않는다")
        void doesNotChangeEstimate() throws Exception {
            Long dealId = saveDealScheduled(saveBusiness(1L), "거래", DealStatus.ESTIMATE_CONFIRMED, null);

            mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isOk());

            assertThat(estimateRepository.findAll())
                    .filteredOn(estimate -> estimate.getDealId().equals(dealId))
                    .singleElement()
                    .satisfies(estimate -> assertThat(estimate.getScheduledDate()).isNull());
        }

        @Test
        @DisplayName("작업 예정일이 없거나 null이면 400 VALIDATION_FAILED와 REQUIRED 오류를 반환한다")
        void rejectsMissingWorkScheduledDate() throws Exception {
            Long dealId = saveDealScheduled(saveBusiness(1L), "거래", DealStatus.ESTIMATE_CONFIRMED, null);

            for (String body : new String[] {"{}", "{\"workScheduledDate\": null}"}) {
                mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                        .andExpect(jsonPath("$.error.details[0].field").value("workScheduledDate"))
                        .andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));
            }
        }

        @Test
        @DisplayName("시각이 붙은 값은 날짜 형식이 아니므로 400 VALIDATION_FAILED를 반환하고 일정을 저장하지 않는다")
        void rejectsDateTimeValue() throws Exception {
            Long dealId = saveDealScheduled(saveBusiness(1L), "거래", DealStatus.ESTIMATE_CONFIRMED, null);

            mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"workScheduledDate\": \"2026-12-28T14:00:00+09:00\"}"))
                    .andExpect(status().isBadRequest());

            assertThat(dealRepository.findById(dealId).orElseThrow().getScheduledDate()).isNull();
        }

        @Test
        @DisplayName("견적 확정이나 작업 중이 아닌 거래는 409 INVALID_DEAL_STATUS를 반환하고 일정을 바꾸지 않는다")
        void rejectsOtherStatuses() throws Exception {
            LocalDate before = LocalDate.of(2026, 12, 20);
            Long dealId = saveDealScheduled(saveBusiness(1L), "작업 완료 거래", DealStatus.WORK_COMPLETED, before);

            mockMvc.perform(patch(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getScheduledDate()).isEqualTo(before);
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환한다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveDealScheduled(saveBusiness(2L), "남의 거래", DealStatus.ESTIMATE_CONFIRMED, null);

            mockMvc.perform(patch(PATH, othersDealId).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(patch(PATH, 999_999L).header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isNotFound());

            assertThat(dealRepository.findById(othersDealId).orElseThrow().getScheduledDate()).isNull();
        }

        @Test
        @DisplayName("거래 ID가 숫자가 아니면 400 VALIDATION_FAILED를 반환한다")
        void rejectsNonNumericDealId() throws Exception {
            mockMvc.perform(patch(PATH, "abc").header(AUTHORIZATION, "Bearer mock-1")
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }
    }

    @Nested
    @DisplayName("오늘 처리할 거래 조회 (GET /api/v1/deals/today)")
    class GetTodayDeals {

        private static final String PATH = "/api/v1/deals/today";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(get(PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"))
                    .andExpect(jsonPath("$.error.retryable").value(false));
        }

        @Test
        @DisplayName("오늘 처리할 거래가 없으면 빈 목록과 totalCount 0을 반환하고 no-store를 내려준다")
        void returnsEmptyListWithNoStore() throws Exception {
            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        @DisplayName("입금 카드를 먼저, 작업 카드를 나중에 두고 각 묶음 안에서는 거래 ID가 큰 순서로 정렬한다")
        void sortsPaymentCardsBeforeWorkCardsThenByDealIdDescending() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            Long work1 = saveDealScheduled(businessId, "작업 1", DealStatus.WORK_IN_PROGRESS, today);
            Long payment1 = saveUnpaidDeal(businessId, "입금 1", DealStatus.PAYMENT_PENDING, today, 100_000);
            Long work2 = saveDealScheduled(businessId, "작업 2", DealStatus.WORK_IN_PROGRESS, today);
            Long payment2 = saveUnpaidDeal(businessId, "입금 2", DealStatus.WORK_COMPLETED, today, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(payment2.toString()))
                    .andExpect(jsonPath("$.items[0].type").value("PAYMENT_DUE_TODAY"))
                    .andExpect(jsonPath("$.items[1].dealId").value(payment1.toString()))
                    .andExpect(jsonPath("$.items[1].type").value("PAYMENT_DUE_TODAY"))
                    .andExpect(jsonPath("$.items[2].dealId").value(work2.toString()))
                    .andExpect(jsonPath("$.items[2].type").value("WORK_SCHEDULED_TODAY"))
                    .andExpect(jsonPath("$.items[3].dealId").value(work1.toString()))
                    .andExpect(jsonPath("$.items[3].type").value("WORK_SCHEDULED_TODAY"))
                    .andExpect(jsonPath("$.totalCount").value(4));
        }

        @Test
        @DisplayName("입금 카드는 거래명, 고객명, 상태, 받을 금액, 입금 예정일을 반환한다")
        void returnsPaymentCardFields() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            Long dealId = saveUnpaidDeal(businessId, "보일러 점검", DealStatus.PAYMENT_PENDING, today, 300_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("보일러 점검"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].status").value("PAYMENT_PENDING"))
                    .andExpect(jsonPath("$.items[0].type").value("PAYMENT_DUE_TODAY"))
                    .andExpect(jsonPath("$.items[0].remainingAmount").value(300_000))
                    .andExpect(jsonPath("$.items[0].paymentDueDate").value(today.toString()))
                    .andExpect(jsonPath("$.items[0].workScheduledDate").doesNotExist());
        }

        @Test
        @DisplayName("작업 카드는 거래명, 고객명, 상태, 작업 예정일을 반환하고 금액은 내려주지 않는다")
        void returnsWorkCardFieldsWithoutAmount() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            Long dealId = saveDealScheduled(businessId, "에어컨 청소", DealStatus.WORK_IN_PROGRESS, today, "김고객");

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.items[0].name").value("에어컨 청소"))
                    .andExpect(jsonPath("$.items[0].customerName").value("김고객"))
                    .andExpect(jsonPath("$.items[0].status").value("WORK_IN_PROGRESS"))
                    .andExpect(jsonPath("$.items[0].type").value("WORK_SCHEDULED_TODAY"))
                    .andExpect(jsonPath("$.items[0].remainingAmount").doesNotExist())
                    .andExpect(jsonPath("$.items[0].workScheduledDate").value(today.toString()))
                    .andExpect(jsonPath("$.items[0].paymentDueDate").doesNotExist());
        }

        @Test
        @DisplayName("받을 금액은 견적서 합계에 추가 금액을 더하고 차감 금액과 이미 받은 돈을 뺀 남은 돈이다")
        void remainingAmountAppliesAdjustmentsAndPayments() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            Long dealId = saveUnpaidDeal(businessId, "거래", DealStatus.PAYMENT_PENDING, today, 300_000);
            invoiceRepository.save(InvoiceFixture.invoice(dealId, InvoiceFixture.addition(30_000), InvoiceFixture.deduction(10_000)));
            paymentRepository.save(Payment.create(dealId, new Money(100_000), today, PaymentMethod.CASH));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[0].remainingAmount").value(220_000));
        }

        @Test
        @DisplayName("남은 돈이 0원인 입금 거래는 목록과 totalCount에서 제외한다")
        void excludesPaymentDealsWithoutRemainingAmount() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            Long paidInFull = saveUnpaidDeal(businessId, "전액 받음", DealStatus.WORK_COMPLETED, today, 100_000);
            Long remaining = saveUnpaidDeal(businessId, "남음", DealStatus.PAYMENT_PENDING, today, 100_000);
            paymentRepository.save(Payment.create(paidInFull, new Money(100_000), today, PaymentMethod.CASH));

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].dealId").value(remaining.toString()))
                    .andExpect(jsonPath("$.totalCount").value(1));
        }

        @Test
        @DisplayName("입금 예정일이 오늘이 아닌 입금 거래는 기한이 지났어도 제외한다")
        void excludesPaymentDealsNotDueToday() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            saveUnpaidDeal(businessId, "기한 지남", DealStatus.PAYMENT_PENDING, today.minusDays(1), 100_000);
            saveUnpaidDeal(businessId, "내일", DealStatus.PAYMENT_PENDING, today.plusDays(1), 100_000);
            saveUnpaidDeal(businessId, "예정일 미정", DealStatus.WORK_COMPLETED, null, 100_000);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        @DisplayName("작업 예정일이 오늘이 아니거나 작업 중이 아닌 거래는 작업 카드에서 제외한다")
        void excludesWorkDealsNotScheduledTodayOrNotInProgress() throws Exception {
            Long businessId = saveBusiness(1L);
            LocalDate today = LocalDate.now(clock);
            saveDealScheduled(businessId, "어제", DealStatus.WORK_IN_PROGRESS, today.minusDays(1));
            saveDealScheduled(businessId, "내일", DealStatus.WORK_IN_PROGRESS, today.plusDays(1));
            saveDealScheduled(businessId, "일정 미정", DealStatus.WORK_IN_PROGRESS, null);
            saveDealScheduled(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, today);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalCount").value(0));
        }

        @Test
        @DisplayName("로그인한 회원의 거래만 반환한다")
        void returnsDealsOfLoginMemberOnly() throws Exception {
            Long businessId = saveBusiness(1L);
            Long otherBusinessId = saveBusiness(2L);
            LocalDate today = LocalDate.now(clock);
            saveUnpaidDeal(businessId, "내 입금", DealStatus.PAYMENT_PENDING, today, 100_000);
            saveDealScheduled(businessId, "내 작업", DealStatus.WORK_IN_PROGRESS, today);
            saveUnpaidDeal(otherBusinessId, "남의 입금", DealStatus.PAYMENT_PENDING, today, 100_000);
            saveDealScheduled(otherBusinessId, "남의 작업", DealStatus.WORK_IN_PROGRESS, today);

            mockMvc.perform(get(PATH).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(jsonPath("$.items[*].name", containsInAnyOrder("내 입금", "내 작업")))
                    .andExpect(jsonPath("$.totalCount").value(2));
        }
    }

    private Long saveBusiness(Long memberId) {
        return businessRepository.save(Business.create(memberId)).getBusinessId();
    }

    private void saveDeal(Long businessId, DealStatus status, LocalDate scheduledDate, LocalDate paymentDueDate) {
        dealRepository.save(DealFixture.deal(businessId, status, scheduledDate, paymentDueDate));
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

    private Long saveDealStatusChangedAt(Long businessId, String name, LocalDateTime sentAt, LocalDateTime statusChangedAt) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, DealStatus.ESTIMATE_SENT, null, null, statusChangedAt));
        Estimate estimate = estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), "고객", 100_000));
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

    private Long saveUnpaidDeal(
            Long businessId,
            String name,
            DealStatus status,
            LocalDate paymentDueDate,
            long totalAmount
    ) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, null, paymentDueDate));
        estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), "김고객", totalAmount));
        return deal.getDealId();
    }

    private Long saveDealScheduled(Long businessId, String name, DealStatus status, LocalDate scheduledDate) {
        return saveDealScheduled(businessId, name, status, scheduledDate, "고객");
    }

    private Long saveDealScheduled(
            Long businessId,
            String name,
            DealStatus status,
            LocalDate scheduledDate,
            String customerName
    ) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, scheduledDate, null));
        estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), customerName, 100_000));
        return deal.getDealId();
    }
}
