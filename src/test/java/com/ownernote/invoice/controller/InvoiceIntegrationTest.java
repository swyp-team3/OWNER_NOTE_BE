package com.ownernote.invoice.controller;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.repository.InvoiceRepository;
import com.ownernote.payment.domain.Payment;
import com.ownernote.payment.domain.PaymentMethod;
import com.ownernote.payment.repository.PaymentRepository;
import com.ownernote.support.DealFixture;
import com.ownernote.support.EstimateFixture;
import com.ownernote.support.InvoiceFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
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
class InvoiceIntegrationTest {

    private static final LocalDateTime ACCEPTED_AT = LocalDateTime.of(2026, 12, 27, 18, 5);
    private static final LocalDateTime COMPLETED_AT = LocalDateTime.of(2026, 12, 28, 16, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private DealRepository dealRepository;

    @Autowired
    private EstimateRepository estimateRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Nested
    @DisplayName("청구서 작성 데이터 조회 (GET /api/v1/deals/{dealId}/invoice-context)")
    class GetInvoiceContext {

        private static final String PATH = "/api/v1/deals/{dealId}/invoice-context";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(get(PATH, 1L))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("거래 ID가 숫자가 아니면 400 VALIDATION_FAILED를 반환하고 dealId 오류를 알려준다")
        void rejectsNonNumericDealId() throws Exception {
            mockMvc.perform(get(PATH, "abc").header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환한다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveDeal(saveBusiness(2L), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(get(PATH, 999_999L).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(get(PATH, othersDealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("작업 완료 거래는 거래·견적·입금 내역과 남은 돈을 평평한 응답으로 반환한다")
        void returnsInvoiceContext() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);
            savePayment(dealId, 50_000, LocalDate.of(2026, 12, 27), PaymentMethod.BANK_TRANSFER);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.dealName").value("에어컨 청소"))
                    .andExpect(jsonPath("$.estimateId").isString())
                    .andExpect(jsonPath("$.customerName").value("김고객"))
                    .andExpect(jsonPath("$.customerCompanyName").doesNotExist())
                    .andExpect(jsonPath("$.estimateAcceptedDate").value("2026-12-27"))
                    .andExpect(jsonPath("$.workCompletedDate").value("2026-12-28"))
                    .andExpect(jsonPath("$.estimateTotalAmount").value(160_000))
                    .andExpect(jsonPath("$.payments.length()").value(1))
                    .andExpect(jsonPath("$.payments[0].paymentId").isString())
                    .andExpect(jsonPath("$.payments[0].paidDate").value("2026-12-27"))
                    .andExpect(jsonPath("$.payments[0].amount").value(50_000))
                    .andExpect(jsonPath("$.payments[0].paymentMethod").value("BANK_TRANSFER"))
                    .andExpect(jsonPath("$.payments[0].depositCoveredAmount").value(50_000))
                    .andExpect(jsonPath("$.receivedAmount").value(50_000))
                    .andExpect(jsonPath("$.remainingAmount").value(110_000))
                    .andExpect(jsonPath("$.paymentDueDate").value("2026-12-31"))
                    .andExpect(jsonPath("$.estimate").doesNotExist());
        }

        @Test
        @DisplayName("입금은 입금일 순서로 보여주고 계약금을 먼저 채운 금액을 입금마다 계산한다")
        void listsPaymentsInOrderWithDepositCoveredAmounts() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.PAYMENT_COMPLETED, 160_000, 50_000);
            savePayment(dealId, 130_000, LocalDate.of(2026, 12, 28), PaymentMethod.CARD);
            savePayment(dealId, 30_000, LocalDate.of(2026, 12, 27), PaymentMethod.BANK_TRANSFER);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.payments[0].amount").value(30_000))
                    .andExpect(jsonPath("$.payments[0].depositCoveredAmount").value(30_000))
                    .andExpect(jsonPath("$.payments[1].amount").value(130_000))
                    .andExpect(jsonPath("$.payments[1].paymentMethod").value("CARD"))
                    .andExpect(jsonPath("$.payments[1].depositCoveredAmount").value(20_000))
                    .andExpect(jsonPath("$.receivedAmount").value(160_000))
                    .andExpect(jsonPath("$.remainingAmount").value(0));
        }

        @Test
        @DisplayName("입금이 없으면 입금 내역은 빈 배열이고 남은 돈은 견적 합계다")
        void returnsEmptyPaymentsWithoutPayments() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.payments").isEmpty())
                    .andExpect(jsonPath("$.receivedAmount").value(0))
                    .andExpect(jsonPath("$.remainingAmount").value(160_000));
        }

        @Test
        @DisplayName("사업자 고객은 상호명을 함께 반환하고 입금 예정일이 없으면 생략한다")
        void returnsCompanyNameAndOmitsPaymentDueDate() throws Exception {
            Deal deal = dealRepository.save(DealFixture.deal(saveBusiness(1L), "사무실 청소", DealStatus.WORK_COMPLETED, null, null));
            Estimate estimate = EstimateFixture.acceptedEstimate(deal.getDealId(), "박대표", 100_000, 0, ACCEPTED_AT);
            ReflectionTestUtils.setField(estimate, "customerCompanyName", "맑은 상사");
            estimateRepository.save(estimate);

            mockMvc.perform(get(PATH, deal.getDealId()).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerName").value("박대표"))
                    .andExpect(jsonPath("$.customerCompanyName").value("맑은 상사"))
                    .andExpect(jsonPath("$.paymentDueDate").doesNotExist());
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 쓰지 않고 유효한 견적서 기준으로 반환한다")
        void ignoresCanceledEstimate() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);
            estimateRepository.save(EstimateFixture.canceledEstimate(dealId, "옛 고객", 999_000));

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerName").value("김고객"))
                    .andExpect(jsonPath("$.estimateTotalAmount").value(160_000));
        }

        @Test
        @DisplayName("청구서 없이 입금 완료가 된 거래도 추가 청구를 위해 조회할 수 있다")
        void allowsPaymentCompletedWithoutInvoice() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.PAYMENT_COMPLETED, 160_000, 50_000);
            savePayment(dealId, 160_000, LocalDate.of(2026, 12, 27), PaymentMethod.CASH);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.receivedAmount").value(160_000))
                    .andExpect(jsonPath("$.remainingAmount").value(0));
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"ESTIMATE_SENT", "ESTIMATE_VIEWED", "ESTIMATE_CONFIRMED", "WORK_IN_PROGRESS"})
        @DisplayName("작업을 완료하기 전 거래는 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsBeforeWorkCompleted(DealStatus status) throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), status, 160_000, 50_000);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"))
                    .andExpect(jsonPath("$.error.retryable").value(false));
        }

        @Test
        @DisplayName("청구서를 건너뛴 청구/입금대기 거래는 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsSkippedPaymentPending() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.PAYMENT_PENDING, 160_000, 50_000);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @Test
        @DisplayName("청구서를 건너뛰고 입금 완료가 된 거래도 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsSkippedAndPaid() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.PAYMENT_PENDING, 160_000, 50_000);
            dealRepository.findById(dealId).orElseThrow().completePayment(COMPLETED_AT);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @Test
        @DisplayName("청구서를 이미 보낸 거래는 409 INVOICE_ALREADY_ISSUED를 반환한다")
        void rejectsAlreadyIssued() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);
            Deal deal = dealRepository.findById(dealId).orElseThrow();
            deal.sendInvoice(COMPLETED_AT);
            invoiceRepository.save(InvoiceFixture.invoice(dealId));

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVOICE_ALREADY_ISSUED"));
        }
    }

    @Nested
    @DisplayName("청구 건너뛰기 (POST /api/v1/deals/{dealId}/invoice/skip)")
    class SkipInvoice {

        private static final String PATH = "/api/v1/deals/{dealId}/invoice/skip";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(post(PATH, 1L))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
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
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환하고 다른 회원의 거래는 바꾸지 않는다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveDeal(saveBusiness(2L), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, 999_999L).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(post(PATH, othersDealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

            Deal others = dealRepository.findById(othersDealId).orElseThrow();
            assertThat(others.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(others.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("작업 완료 거래는 본문 없이 청구/입금대기로 바꾸고 건너뜀으로 기록한다")
        void skipsInvoiceOfWorkCompletedDeal() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                    .andExpect(jsonPath("$.invoiceSkipped").value(true));

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.isInvoiceSkipped()).isTrue();
            assertThat(deal.getStatusChangedAt()).isAfter(COMPLETED_AT);
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("건너뛴 거래는 청구서 작성 데이터를 더 이상 조회할 수 없다")
        void blocksInvoiceContextAfterSkip() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/deals/{dealId}/invoice-context", dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"WORK_COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("작업 완료가 아닌 거래는 409 INVALID_DEAL_STATUS를 반환하고 거래를 바꾸지 않는다")
        void rejectsNonWorkCompletedDeal(DealStatus status) throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), status, 160_000, 50_000);
            boolean skippedBefore = dealRepository.findById(dealId).orElseThrow().isInvoiceSkipped();

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"))
                    .andExpect(jsonPath("$.error.retryable").value(false));

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(status);
            assertThat(deal.isInvoiceSkipped()).isEqualTo(skippedBefore);
        }

        @Test
        @DisplayName("이미 건너뛴 거래를 다시 건너뛰면 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsSkippingTwice() throws Exception {
            Long dealId = saveDeal(saveBusiness(1L), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isOk());
            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, "Bearer mock-1"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }
    }

    private Long saveBusiness(Long memberId) {
        return businessRepository.save(Business.create(memberId)).getBusinessId();
    }

    private Long saveDeal(Long businessId, DealStatus status, long totalAmount, long depositAmount) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, "에어컨 청소", status, null, LocalDate.of(2026, 12, 31), COMPLETED_AT));
        estimateRepository.save(EstimateFixture.acceptedEstimate(deal.getDealId(), "김고객", totalAmount, depositAmount, ACCEPTED_AT));
        return deal.getDealId();
    }

    private void savePayment(Long dealId, long amount, LocalDate paidDate, PaymentMethod method) {
        paymentRepository.save(Payment.create(dealId, new Money(amount), paidDate, method));
    }
}
