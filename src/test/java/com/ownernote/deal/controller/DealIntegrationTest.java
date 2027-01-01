package com.ownernote.deal.controller;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.support.DealFixture;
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

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private Long saveBusiness(Long memberId) {
        return businessRepository.save(Business.create(memberId)).getBusinessId();
    }

    private void saveDeal(Long businessId, DealStatus status, LocalDateTime scheduledAt, LocalDate paymentDueDate) {
        dealRepository.save(DealFixture.deal(businessId, status, scheduledAt, paymentDueDate));
    }
}
