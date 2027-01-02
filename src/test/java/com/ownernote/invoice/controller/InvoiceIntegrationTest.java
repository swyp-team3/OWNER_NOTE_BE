package com.ownernote.invoice.controller;

import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.business.domain.BankCode;
import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import com.ownernote.invoice.domain.Invoice;
import com.ownernote.invoice.repository.InvoiceRepository;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import com.ownernote.payment.domain.Payment;
import com.ownernote.payment.domain.PaymentMethod;
import com.ownernote.payment.repository.PaymentRepository;
import com.ownernote.support.DealFixture;
import com.ownernote.support.EstimateFixture;
import com.ownernote.support.InvoiceFixture;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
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

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SessionTokenService sessionTokenService;

    private Long memberId;
    private Long otherMemberId;
    private String authorization;

    @BeforeEach
    void issueLoginToken() {
        memberId = memberRepository.save(Member.create(OAuthProvider.KAKAO, "invoice-member", null, null)).getMemberId();
        otherMemberId = memberRepository.save(Member.create(OAuthProvider.KAKAO, "invoice-other", null, null)).getMemberId();
        authorization = "Bearer " + sessionTokenService.issue(memberId).accessToken();
    }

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
            mockMvc.perform(get(PATH, "abc").header(AUTHORIZATION, authorization))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환한다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveDeal(saveBusiness(otherMemberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(get(PATH, 999_999L).header(AUTHORIZATION, authorization))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(get(PATH, othersDealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("작업 완료 거래는 거래·견적·입금 내역과 남은 돈을 평평한 응답으로 반환한다")
        void returnsInvoiceContext() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);
            savePayment(dealId, 50_000, LocalDate.of(2026, 12, 27), PaymentMethod.BANK_TRANSFER);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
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
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.PAYMENT_COMPLETED, 160_000, 50_000);
            savePayment(dealId, 130_000, LocalDate.of(2026, 12, 28), PaymentMethod.CARD);
            savePayment(dealId, 30_000, LocalDate.of(2026, 12, 27), PaymentMethod.BANK_TRANSFER);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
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
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.payments").isEmpty())
                    .andExpect(jsonPath("$.receivedAmount").value(0))
                    .andExpect(jsonPath("$.remainingAmount").value(160_000));
        }

        @Test
        @DisplayName("사업자 고객은 상호명을 함께 반환하고 입금 예정일이 없으면 생략한다")
        void returnsCompanyNameAndOmitsPaymentDueDate() throws Exception {
            Deal deal = dealRepository.save(DealFixture.deal(saveBusiness(memberId), "사무실 청소", DealStatus.WORK_COMPLETED, null, null));
            Estimate estimate = EstimateFixture.acceptedEstimate(deal.getDealId(), "박대표", 100_000, 0, ACCEPTED_AT);
            ReflectionTestUtils.setField(estimate, "customerCompanyName", "맑은 상사");
            estimateRepository.save(estimate);

            mockMvc.perform(get(PATH, deal.getDealId()).header(AUTHORIZATION, authorization))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerName").value("박대표"))
                    .andExpect(jsonPath("$.customerCompanyName").value("맑은 상사"))
                    .andExpect(jsonPath("$.paymentDueDate").doesNotExist());
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 쓰지 않고 유효한 견적서 기준으로 반환한다")
        void ignoresCanceledEstimate() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);
            estimateRepository.save(EstimateFixture.canceledEstimate(dealId, "옛 고객", 999_000));

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerName").value("김고객"))
                    .andExpect(jsonPath("$.estimateTotalAmount").value(160_000));
        }

        @Test
        @DisplayName("유효한 견적서가 없으면 404 RESOURCE_NOT_FOUND를 반환한다")
        void returns404WhenNoValidEstimate() throws Exception {
            Long dealId = saveDealWithoutEstimate(DealStatus.WORK_COMPLETED);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("청구서 없이 입금 완료가 된 거래도 추가 청구를 위해 조회할 수 있다")
        void allowsPaymentCompletedWithoutInvoice() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.PAYMENT_COMPLETED, 160_000, 50_000);
            savePayment(dealId, 160_000, LocalDate.of(2026, 12, 27), PaymentMethod.CASH);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.receivedAmount").value(160_000))
                    .andExpect(jsonPath("$.remainingAmount").value(0));
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"ESTIMATE_SENT", "ESTIMATE_VIEWED", "ESTIMATE_CONFIRMED", "WORK_IN_PROGRESS"})
        @DisplayName("작업을 완료하기 전 거래는 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsBeforeWorkCompleted(DealStatus status) throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), status, 160_000, 50_000);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"))
                    .andExpect(jsonPath("$.error.retryable").value(false));
        }

        @Test
        @DisplayName("청구서를 건너뛴 청구/입금대기 거래는 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsSkippedPaymentPending() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.PAYMENT_PENDING, 160_000, 50_000);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @Test
        @DisplayName("청구서를 건너뛰고 입금 완료가 된 거래도 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsSkippedAndPaid() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.PAYMENT_PENDING, 160_000, 50_000);
            dealRepository.findById(dealId).orElseThrow().completePayment(COMPLETED_AT);

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @Test
        @DisplayName("청구서를 이미 보낸 거래는 409 INVOICE_ALREADY_ISSUED를 반환한다")
        void rejectsAlreadyIssued() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);
            Deal deal = dealRepository.findById(dealId).orElseThrow();
            deal.sendInvoice(COMPLETED_AT, new Money(1));
            invoiceRepository.save(InvoiceFixture.invoice(dealId));

            mockMvc.perform(get(PATH, dealId).header(AUTHORIZATION, authorization))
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
            mockMvc.perform(post(PATH, "abc").header(AUTHORIZATION, authorization))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환하고 다른 회원의 거래는 바꾸지 않는다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveDeal(saveBusiness(otherMemberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, 999_999L).header(AUTHORIZATION, authorization))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(post(PATH, othersDealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

            Deal others = dealRepository.findById(othersDealId).orElseThrow();
            assertThat(others.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(others.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("작업 완료 거래는 본문 없이 청구/입금대기로 바꾸고 건너뜀으로 기록한다")
        void skipsInvoiceOfWorkCompletedDeal() throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, authorization))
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
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/v1/deals/{dealId}/invoice-context", dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"WORK_COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("작업 완료가 아닌 거래는 409 INVALID_DEAL_STATUS를 반환하고 거래를 바꾸지 않는다")
        void rejectsNonWorkCompletedDeal(DealStatus status) throws Exception {
            Long dealId = saveDeal(saveBusiness(memberId), status, 160_000, 50_000);
            boolean skippedBefore = dealRepository.findById(dealId).orElseThrow().isInvoiceSkipped();

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, authorization))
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
            Long dealId = saveDeal(saveBusiness(memberId), DealStatus.WORK_COMPLETED, 160_000, 50_000);

            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isOk());
            mockMvc.perform(post(PATH, dealId).header(AUTHORIZATION, authorization))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }
    }

    @Nested
    @DisplayName("청구서 발송 (POST /api/v1/deals/{dealId}/invoice)")
    class SendInvoice {

        private static final String PATH = "/api/v1/deals/{dealId}/invoice";
        private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(post(PATH, 1L).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("청구서를 발송하면 청구서와 조정 항목을 저장하고, 견적 합계에 조정 금액을 더하고 기존 입금을 뺀 금액을 청구해 입금 대기로 바꾼다")
        void sendsInvoiceWithAddition() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 727_273, 72_727, TODAY.plusDays(3));
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.BANK_TRANSFER);
            Estimate estimate = validEstimate(dealId);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "전원 배선 교체",
                             "reason": "현장 확인 후 추가", "quantity": 1, "unit": "식", "unitPrice": 50000, "vatType": "INCLUSIVE"}],
                             "customerNote": "배선 교체 비용이 추가되었습니다."}"""))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.dealId").value(dealId.toString()))
                    .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                    .andExpect(jsonPath("$.invoice.invoiceNumber").value(
                            "I-" + TODAY.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + dealId))
                    .andExpect(jsonPath("$.invoice.supplyAmount").value(772_728))
                    .andExpect(jsonPath("$.invoice.vatAmount").value(77_272))
                    .andExpect(jsonPath("$.invoice.totalAmount").value(850_000))
                    .andExpect(jsonPath("$.invoice.receivedAmountAtIssue").value(300_000))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(550_000))
                    .andExpect(jsonPath("$.invoice.receivedAmount").value(300_000))
                    .andExpect(jsonPath("$.invoice.remainingAmount").value(550_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].adjustmentType").value("ADDITION"))
                    .andExpect(jsonPath("$.invoice.adjustments[0].title").value("전원 배선 교체"))
                    .andExpect(jsonPath("$.invoice.adjustments[0].reason").value("현장 확인 후 추가"))
                    .andExpect(jsonPath("$.invoice.adjustments[0].unit").value("식"))
                    .andExpect(jsonPath("$.invoice.adjustments[0].amount").value(50_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].supplyAmount").value(45_455))
                    .andExpect(jsonPath("$.invoice.adjustments[0].vatAmount").value(4_545))
                    .andExpect(jsonPath("$.invoice.customerNote").value("배선 교체 비용이 추가되었습니다."))
                    .andExpect(jsonPath("$.invoice.issuedDate").value(TODAY.toString()))
                    .andExpect(jsonPath("$.invoice.estimateNumber").value(estimate.getEstimateNumber()))
                    .andExpect(jsonPath("$.invoice.payments[0].paidDate").value("2026-12-10"))
                    .andExpect(jsonPath("$.invoice.payments[0].amount").value(300_000))
                    .andExpect(jsonPath("$.invoice.payments[0].paymentMethod").doesNotExist());

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.isInvoiceSkipped()).isFalse();
            assertThat(invoiceRepository.existsByDealId(dealId)).isTrue();
        }

        @Test
        @DisplayName("저장한 청구서는 금액 스냅샷과 조정 항목, 발송 요청 일시를 가진다")
        void savesInvoiceSnapshot() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 727_273, 72_727, TODAY.plusDays(3));
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.BANK_TRANSFER);

            String response = mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "필터 교체",
                             "quantity": 1, "unit": "식", "unitPrice": 50000, "vatType": "INCLUSIVE"}]}"""))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            String invoiceId = JsonPath.read(response, "$.invoice.invoiceId");
            Invoice invoice = invoiceRepository.findById(Long.parseLong(invoiceId)).orElseThrow();

            assertThat(invoice.getDealId()).isEqualTo(dealId);
            assertThat(invoice.getSupplyAmount()).isEqualTo(new Money(772_728));
            assertThat(invoice.getVatAmount()).isEqualTo(new Money(77_272));
            assertThat(invoice.getTotalAmount()).isEqualTo(new Money(850_000));
            assertThat(invoice.getPaidAmountAtIssue()).isEqualTo(new Money(300_000));
            assertThat(invoice.getBillingAmount()).isEqualTo(new Money(550_000));
            assertThat(invoice.getSendRequestedAt()).isNotNull();
            assertThat(invoice.getAdjustments()).hasSize(1);
            assertThat(invoice.getAdjustments().getFirst().getInvoice()).isSameAs(invoice);
            assertThat(invoice.getAdjustments().getFirst().getUnit()).isEqualTo("식");
        }

        @Test
        @DisplayName("부가세 해당 없음 조정 항목은 조정 금액 전체가 공급가액이고 세액은 0원이다")
        void keepsVatZeroWhenEstimateIsNotApplicable() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 50_000, "")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.supplyAmount").value(850_000))
                    .andExpect(jsonPath("$.invoice.vatAmount").value(0))
                    .andExpect(jsonPath("$.invoice.totalAmount").value(850_000))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(550_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].supplyAmount").value(50_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].vatAmount").value(0));
        }

        @Test
        @DisplayName("수량 단위를 보내지 않으면 조정 항목 응답에서 단위를 생략한다")
        void omitsUnitWhenNotSent() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.adjustments[0].unit").doesNotExist());

            Invoice invoice = invoiceRepository.findAll().getFirst();
            assertThat(invoice.getAdjustments().getFirst().getUnit()).isNull();
        }

        @Test
        @DisplayName("부가세 별도 조정 항목은 세액을 더한 금액을 합계에 반영하고 그만큼 더 청구한다")
        void addsVatOnTopOfExclusiveAddition() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);

            mockMvc.perform(send(dealId, additionBody(VatType.EXCLUSIVE, 50_000, "")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.supplyAmount").value(850_000))
                    .andExpect(jsonPath("$.invoice.vatAmount").value(5_000))
                    .andExpect(jsonPath("$.invoice.totalAmount").value(855_000))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(555_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].vatType").value("EXCLUSIVE"))
                    .andExpect(jsonPath("$.invoice.adjustments[0].supplyAmount").value(50_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].vatAmount").value(5_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].amount").value(55_000));
        }

        @Test
        @DisplayName("조정 항목마다 다른 부가세 유형을 보내면 항목별로 계산해 더하고 뺀다")
        void calculatesEachAdjustmentByItsVatType() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 727_273, 72_727, null);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [
                              {"adjustmentType": "ADDITION", "title": "배선 교체", "quantity": 1, "unitPrice": 50000, "vatType": "INCLUSIVE"},
                              {"adjustmentType": "ADDITION", "title": "필터", "quantity": 1, "unitPrice": 10000, "vatType": "EXCLUSIVE"},
                              {"adjustmentType": "DEDUCTION", "title": "할인", "quantity": 1, "unitPrice": 5000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.supplyAmount").value(777_728))
                    .andExpect(jsonPath("$.invoice.vatAmount").value(78_272))
                    .andExpect(jsonPath("$.invoice.totalAmount").value(856_000))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(856_000))
                    .andExpect(jsonPath("$.invoice.adjustments.length()").value(3));
        }

        @Test
        @DisplayName("차감 항목은 합계와 청구금액에서 뺀다")
        void subtractsDeduction() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "DEDUCTION", "title": "할인",
                             "quantity": 1, "unitPrice": 100000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.totalAmount").value(700_000))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(400_000))
                    .andExpect(jsonPath("$.invoice.adjustments[0].adjustmentType").value("DEDUCTION"))
                    .andExpect(jsonPath("$.invoice.adjustments[0].amount").value(100_000));
        }

        @Test
        @DisplayName("조정 항목 없이 보내면 견적 합계에서 받은 돈을 뺀 금액을 청구한다")
        void sendsInvoiceWithoutAdjustments() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);

            mockMvc.perform(send(dealId, """
                            {"adjustments": []}"""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(500_000))
                    .andExpect(jsonPath("$.invoice.adjustments").isEmpty());
        }

        @Test
        @DisplayName("전액을 받아 입금 완료된 거래도 추가 금액을 청구하면 입금 대기로 돌아간다")
        void sendsAdditionalInvoiceAfterPaymentCompleted() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.PAYMENT_COMPLETED, 160_000, 0, null);
            savePayment(dealId, 160_000, LocalDate.of(2026, 12, 27), PaymentMethod.CARD);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PAYMENT_PENDING"))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(10_000))
                    .andExpect(jsonPath("$.invoice.receivedAmountAtIssue").value(160_000))
                    .andExpect(jsonPath("$.invoice.remainingAmount").value(10_000));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
        }

        @Test
        @DisplayName("차감으로 청구금액이 0원이면 청구서와 조정 항목을 저장하고 입금 완료로 바꾼다")
        void completesPaymentWhenBillingAmountIsZero() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "DEDUCTION", "title": "할인",
                             "quantity": 1, "unitPrice": 500000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PAYMENT_COMPLETED"))
                    .andExpect(jsonPath("$.invoice.totalAmount").value(300_000))
                    .andExpect(jsonPath("$.invoice.invoiceAmount").value(0))
                    .andExpect(jsonPath("$.invoice.remainingAmount").value(0));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(invoiceRepository.existsByDealId(dealId)).isTrue();
        }

        @Test
        @DisplayName("청구금액이 0원이어서 입금 완료가 된 거래도 이미 청구서를 보냈다면 다시 보낼 수 없다(409 INVOICE_ALREADY_ISSUED)")
        void rejectsInvoiceAfterZeroBilling() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);
            String deduction = """
                    {"adjustments": [{"adjustmentType": "DEDUCTION", "title": "할인",
                     "quantity": 1, "unitPrice": 500000, "vatType": "NOT_APPLICABLE"}]}""";

            mockMvc.perform(send(dealId, deduction)).andExpect(status().isOk());
            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVOICE_ALREADY_ISSUED"));
        }

        @Test
        @DisplayName("입금 예정일을 보내면 거래의 입금 예정일을 바꾸고 응답에도 그 날짜를 담는다")
        void changesDealPaymentDueDate() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, TODAY.plusDays(3));
            LocalDate newDueDate = TODAY.plusDays(10);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, ", \"paymentDueDate\": \"" + newDueDate + "\"")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.paymentDueDate").value(newDueDate.toString()));

            assertThat(dealRepository.findById(dealId).orElseThrow().getPaymentDueDate()).isEqualTo(newDueDate);
        }

        @Test
        @DisplayName("오늘 날짜도 입금 예정일로 보낼 수 있다")
        void acceptsTodayAsPaymentDueDate() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, ", \"paymentDueDate\": \"" + TODAY + "\"")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.paymentDueDate").value(TODAY.toString()));
        }

        @Test
        @DisplayName("입금 예정일을 생략하면 거래의 입금 예정일을 그대로 두고 응답에도 그 날짜를 담는다")
        void keepsDealPaymentDueDateWhenOmitted() throws Exception {
            LocalDate dealDueDate = TODAY.plusDays(3);
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, dealDueDate);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.paymentDueDate").value(dealDueDate.toString()));

            assertThat(dealRepository.findById(dealId).orElseThrow().getPaymentDueDate()).isEqualTo(dealDueDate);
        }

        @Test
        @DisplayName("거래에 입금 예정일이 없고 보내지도 않으면 응답에서 입금 예정일을 생략한다")
        void omitsPaymentDueDateWhenDealHasNone() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoice.paymentDueDate").doesNotExist());
        }

        @Test
        @DisplayName("요청 본문이 비어 있으면 400 VALIDATION_FAILED를 반환하고 빠진 항목을 모두 알려준다")
        void rejectsMissingFields() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, "{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[*].field").value(hasItems("adjustments")));
        }

        @Test
        @DisplayName("조정 항목의 수량이 잘못되면 400 VALIDATION_FAILED를 반환하고 항목 위치를 알려주며 거래를 바꾸지 않는다")
        void rejectsInvalidAdjustment() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "필터",
                             "quantity": 0, "unitPrice": 10000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("adjustments[0].quantity"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("조정 항목에 부가세 유형이 없으면 400 VALIDATION_FAILED를 반환하고 항목 위치를 알려주며 거래를 바꾸지 않는다")
        void rejectsMissingVatType() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "필터",
                             "quantity": 1, "unitPrice": 10000}]}"""))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("adjustments[0].vatType"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("알 수 없는 부가세 유형을 보내면 400을 반환하고 청구서를 저장하지 않는다")
        void rejectsUnknownVatType() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "필터",
                             "quantity": 1, "unitPrice": 10000, "vatType": "WRONG"}]}"""))
                    .andExpect(status().isBadRequest());

            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("유효한 견적서가 없으면 404 RESOURCE_NOT_FOUND를 반환하고 청구서를 저장하지 않는다")
        void returns404WhenNoValidEstimate() throws Exception {
            Long dealId = saveDealWithoutEstimate(DealStatus.WORK_COMPLETED);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("거래 ID가 숫자가 아니면 400 VALIDATION_FAILED를 반환하고 dealId 오류를 알려준다")
        void rejectsNonNumericDealId() throws Exception {
            mockMvc.perform(send("abc", """
                            {"adjustments": []}"""))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }

        @Test
        @DisplayName("없는 거래와 다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환하고 다른 회원의 거래는 바꾸지 않는다")
        void returnsNotFoundForMissingOrOthersDeal() throws Exception {
            Long othersDealId = saveDealWithEstimate(otherMemberId, DealStatus.WORK_COMPLETED, 800_000, 0, null);
            String body = additionBody(VatType.NOT_APPLICABLE, 10_000, "");

            mockMvc.perform(send(999_999L, body))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
            mockMvc.perform(send(othersDealId, body))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));

            assertThat(dealRepository.findById(othersDealId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(invoiceRepository.existsByDealId(othersDealId)).isFalse();
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"WORK_COMPLETED", "PAYMENT_COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("작업 완료나 입금 완료가 아닌 거래는 409 INVALID_DEAL_STATUS를 반환하고 청구서를 저장하지 않는다")
        void rejectsDealNotInvoiceable(DealStatus status) throws Exception {
            Long dealId = saveDealWithEstimate(status, 800_000, 0, null);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, "")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(status);
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("이미 청구서를 보낸 거래는 409 INVOICE_ALREADY_ISSUED를 반환한다")
        void rejectsAlreadyIssued() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            String body = additionBody(VatType.NOT_APPLICABLE, 10_000, "");

            mockMvc.perform(send(dealId, body)).andExpect(status().isOk());
            mockMvc.perform(send(dealId, body))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVOICE_ALREADY_ISSUED"));
        }

        @Test
        @DisplayName("차감이 받을 돈보다 커서 청구금액이 음수가 되면 422 INVALID_ADJUSTMENT를 반환하고 청구서를 저장하지 않는다")
        void rejectsNegativeBillingAmount() throws Exception {
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, null);
            savePayment(dealId, 300_000, LocalDate.of(2026, 12, 10), PaymentMethod.CASH);

            mockMvc.perform(send(dealId, """
                            {"adjustments": [{"adjustmentType": "DEDUCTION", "title": "할인",
                             "quantity": 1, "unitPrice": 600000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.error.code").value("INVALID_ADJUSTMENT"));

            assertThat(dealRepository.findById(dealId).orElseThrow().getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("지난 날짜를 입금 예정일로 보내면 422 PAST_DUE_DATE를 반환하고 거래와 청구서를 바꾸지 않는다")
        void rejectsPastPaymentDueDate() throws Exception {
            LocalDate dealDueDate = TODAY.plusDays(3);
            Long dealId = saveDealWithEstimate(DealStatus.WORK_COMPLETED, 800_000, 0, dealDueDate);

            mockMvc.perform(send(dealId, additionBody(VatType.NOT_APPLICABLE, 10_000, ", \"paymentDueDate\": \"" + TODAY.minusDays(1) + "\"")))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.error.code").value("PAST_DUE_DATE"))
                    .andExpect(jsonPath("$.error.details[0].field").value("paymentDueDate"))
                    .andExpect(jsonPath("$.error.details[0].code").value("INVALID_VALUE"));

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(deal.getPaymentDueDate()).isEqualTo(dealDueDate);
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        private MockHttpServletRequestBuilder send(Object dealId, String body) {
            return postJson(PATH, dealId, body);
        }
    }

    @Nested
    @DisplayName("청구서 미리보기 (POST /api/v1/deals/{dealId}/invoice/preview)")
    class PreviewInvoice {

        private static final String PATH = "/api/v1/deals/{dealId}/invoice/preview";
        private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));
        private static final String ADDITION_AND_DEDUCTION = """
                {"adjustments": [
                  {"adjustmentType": "ADDITION", "title": "필터 교체", "quantity": 1, "unit": "개",
                   "unitPrice": 10000, "vatType": "INCLUSIVE"},
                  {"adjustmentType": "DEDUCTION", "title": "할인", "quantity": 1,
                   "unitPrice": 5000, "vatType": "NOT_APPLICABLE"}],
                 "customerNote": "필터 교체 비용이 추가되었습니다."%s}""";

        @Test
        @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
        void rejectsRequestWithoutToken() throws Exception {
            mockMvc.perform(post(PATH, 1L).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("견적 품목과 조정 항목을 한 줄씩 담고 차감까지 반영한 합계와 청구금액을 계산해 돌려준다")
        void previewsInvoice() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, TODAY.plusDays(3), 30_000);
            savePayment(dealId, 20_000, LocalDate.of(2026, 12, 5), PaymentMethod.CASH);
            savePayment(dealId, 40_000, LocalDate.of(2026, 12, 10), PaymentMethod.BANK_TRANSFER);

            mockMvc.perform(preview(dealId, ADDITION_AND_DEDUCTION.formatted("")))
                    .andExpect(status().isOk())
                    .andExpect(header().string(CACHE_CONTROL, "no-store"))
                    .andExpect(jsonPath("$.customerName").value("김고객"))
                    .andExpect(jsonPath("$.customerCompanyName").doesNotExist())
                    .andExpect(jsonPath("$.issuedDate").value(TODAY.toString()))
                    .andExpect(jsonPath("$.paymentDueDate").value(TODAY.plusDays(3).toString()))
                    .andExpect(jsonPath("$.business.businessName").value("깔끔클린"))
                    .andExpect(jsonPath("$.business.representativeName").value("박사장"))
                    .andExpect(jsonPath("$.business.registrationNumber").value("123-45-67890"))
                    .andExpect(jsonPath("$.business.businessAddress").value("서울특별시 강남구 테헤란로 1"))
                    .andExpect(jsonPath("$.business.businessType").value("서비스업"))
                    .andExpect(jsonPath("$.business.businessCategory").value("청소"))
                    .andExpect(jsonPath("$.business.phone").value("010-1234-5678"))
                    .andExpect(jsonPath("$.business.bank").value("KB국민은행"))
                    .andExpect(jsonPath("$.business.accountNumber").value("123456-78-901234"))
                    .andExpect(jsonPath("$.business.accountHolder").value("박사장"))
                    .andExpect(jsonPath("$.items.length()").value(4))
                    .andExpect(jsonPath("$.items[0].name").value("에어컨 청소"))
                    .andExpect(jsonPath("$.items[0].adjustmentType").doesNotExist())
                    .andExpect(jsonPath("$.items[0].unit").value("대"))
                    .andExpect(jsonPath("$.items[0].quantity").value(1))
                    .andExpect(jsonPath("$.items[0].unitPrice").value(100_000))
                    .andExpect(jsonPath("$.items[0].vatType").value("EXCLUSIVE"))
                    .andExpect(jsonPath("$.items[0].supplyAmount").value(100_000))
                    .andExpect(jsonPath("$.items[0].vatAmount").value(10_000))
                    .andExpect(jsonPath("$.items[1].name").value("출장비"))
                    .andExpect(jsonPath("$.items[1].supplyAmount").value(50_000))
                    .andExpect(jsonPath("$.items[1].vatAmount").value(0))
                    .andExpect(jsonPath("$.items[2].name").value("필터 교체"))
                    .andExpect(jsonPath("$.items[2].adjustmentType").value("ADDITION"))
                    .andExpect(jsonPath("$.items[2].unit").value("개"))
                    .andExpect(jsonPath("$.items[2].vatType").value("INCLUSIVE"))
                    .andExpect(jsonPath("$.items[2].supplyAmount").value(9_091))
                    .andExpect(jsonPath("$.items[2].vatAmount").value(909))
                    .andExpect(jsonPath("$.items[3].name").value("할인"))
                    .andExpect(jsonPath("$.items[3].adjustmentType").value("DEDUCTION"))
                    .andExpect(jsonPath("$.items[3].unit").doesNotExist())
                    .andExpect(jsonPath("$.items[3].supplyAmount").value(5_000))
                    .andExpect(jsonPath("$.supplyAmount").value(154_091))
                    .andExpect(jsonPath("$.vatAmount").value(10_909))
                    .andExpect(jsonPath("$.totalAmount").value(165_000))
                    .andExpect(jsonPath("$.deductionAmount").value(5_000))
                    .andExpect(jsonPath("$.depositAmount").value(30_000))
                    .andExpect(jsonPath("$.depositCoveredDate").value("2026-12-10"))
                    .andExpect(jsonPath("$.receivedAmount").value(60_000))
                    .andExpect(jsonPath("$.invoiceAmount").value(105_000))
                    .andExpect(jsonPath("$.customerNote").value("필터 교체 비용이 추가되었습니다."));
        }

        @Test
        @DisplayName("미리보기는 청구서를 저장하지 않고 거래의 상태와 입금 예정일도 바꾸지 않는다")
        void doesNotChangeAnything() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, TODAY.plusDays(3), 0);
            String newDueDate = ", \"paymentDueDate\": \"" + TODAY.plusDays(10) + "\"";

            mockMvc.perform(preview(dealId, ADDITION_AND_DEDUCTION.formatted(newDueDate)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.paymentDueDate").value(TODAY.plusDays(10).toString()));

            Deal deal = dealRepository.findById(dealId).orElseThrow();
            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(deal.getPaymentDueDate()).isEqualTo(TODAY.plusDays(3));
            assertThat(invoiceRepository.existsByDealId(dealId)).isFalse();
        }

        @Test
        @DisplayName("조정 항목 없이도 견적 품목만으로 미리보기할 수 있고 빼는 금액은 0원이다")
        void previewsWithoutAdjustments() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(2))
                    .andExpect(jsonPath("$.paymentDueDate").doesNotExist())
                    .andExpect(jsonPath("$.customerNote").doesNotExist())
                    .andExpect(jsonPath("$.deductionAmount").value(0))
                    .andExpect(jsonPath("$.totalAmount").value(160_000))
                    .andExpect(jsonPath("$.invoiceAmount").value(160_000));
        }

        @ParameterizedTest
        @EnumSource(value = VatType.class)
        @DisplayName("조정 항목은 부가세 유형마다 공급가액과 세액을 다르게 계산한다")
        void calculatesAdjustmentByVatType(VatType vatType) throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);
            long supply = switch (vatType) {
                case EXCLUSIVE, NOT_APPLICABLE -> 50_000;
                case INCLUSIVE -> 45_455;
            };
            long vat = switch (vatType) {
                case EXCLUSIVE -> 5_000;
                case INCLUSIVE -> 4_545;
                case NOT_APPLICABLE -> 0;
            };

            mockMvc.perform(preview(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "추가", "quantity": 1,
                             "unitPrice": 50000, "vatType": "%s"}]}""".formatted(vatType)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[2].supplyAmount").value(supply))
                    .andExpect(jsonPath("$.items[2].vatAmount").value(vat))
                    .andExpect(jsonPath("$.totalAmount").value(160_000 + supply + vat));
        }

        @Test
        @DisplayName("사업자 고객이면 상호명을 함께 내려주고 사업장 정보가 비어 있으면 그 값은 생략한다")
        void includesCustomerCompanyAndOmitsEmptyBusinessFields() throws Exception {
            Long businessId = saveBusiness(memberId);
            Long dealId = dealRepository.save(DealFixture.deal(
                    businessId, "에어컨 청소", DealStatus.WORK_COMPLETED, null, null, COMPLETED_AT)).getDealId();
            Estimate estimate = EstimateFixture.estimateWithItems(dealId, "김고객", 0, estimateItem("품목", 10_000));
            ReflectionTestUtils.setField(estimate, "customerCompanyName", "김고객 상사");
            estimateRepository.save(estimate);

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customerCompanyName").value("김고객 상사"))
                    .andExpect(jsonPath("$.business.businessName").doesNotExist())
                    .andExpect(jsonPath("$.business.registrationNumber").doesNotExist())
                    .andExpect(jsonPath("$.business.bank").doesNotExist());
        }

        @Test
        @DisplayName("계약금을 아직 다 채우지 못했거나 계약금이 0원이면 계약금 충당 완료일은 생략한다")
        void omitsDepositCoveredDateUnlessDepositIsFilled() throws Exception {
            Long notFilled = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 50_000);
            savePayment(notFilled, 20_000, LocalDate.of(2026, 12, 5), PaymentMethod.CASH);

            mockMvc.perform(preview(notFilled, "{\"adjustments\": []}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.depositAmount").value(50_000))
                    .andExpect(jsonPath("$.depositCoveredDate").doesNotExist());
        }

        @Test
        @DisplayName("계약금이 0원이면 입금이 있어도 계약금 충당 완료일을 생략한다")
        void omitsDepositCoveredDateWhenNoDeposit() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);
            savePayment(dealId, 20_000, LocalDate.of(2026, 12, 5), PaymentMethod.CASH);

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.depositAmount").value(0))
                    .andExpect(jsonPath("$.depositCoveredDate").doesNotExist());
        }

        @Test
        @DisplayName("청구금액이 0원이면 0원으로 돌려준다")
        void returnsZeroInvoiceAmount() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);
            savePayment(dealId, 160_000, LocalDate.of(2026, 12, 5), PaymentMethod.CASH);

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoiceAmount").value(0));
        }

        @Test
        @DisplayName("전액 입금 후 입금 완료가 된 거래도 추가 청구를 미리볼 수 있다")
        void previewsAdditionalChargeAfterPaymentCompleted() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.PAYMENT_COMPLETED, null, 0);
            savePayment(dealId, 160_000, LocalDate.of(2026, 12, 5), PaymentMethod.CASH);

            mockMvc.perform(preview(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "추가", "quantity": 1,
                             "unitPrice": 10000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.invoiceAmount").value(10_000));
        }

        @Test
        @DisplayName("청구금액이 음수이면 422 INVALID_ADJUSTMENT를 반환한다")
        void rejectsNegativeInvoiceAmount() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);

            mockMvc.perform(preview(dealId, """
                            {"adjustments": [{"adjustmentType": "DEDUCTION", "title": "큰 할인", "quantity": 1,
                             "unitPrice": 500000, "vatType": "NOT_APPLICABLE"}]}"""))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.error.code").value("INVALID_ADJUSTMENT"));
        }

        @Test
        @DisplayName("지난 날짜의 입금 예정일은 422 PAST_DUE_DATE를 반환한다")
        void rejectsPastDueDate() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);
            String pastDate = ", \"paymentDueDate\": \"" + TODAY.minusDays(1) + "\"";

            mockMvc.perform(preview(dealId, ADDITION_AND_DEDUCTION.formatted(pastDate)))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.error.code").value("PAST_DUE_DATE"));
        }

        @Test
        @DisplayName("조정 항목에 부가세 유형이 없으면 400 VALIDATION_FAILED를 반환하고 항목 위치를 알려준다")
        void rejectsMissingVatType() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);

            mockMvc.perform(preview(dealId, """
                            {"adjustments": [{"adjustmentType": "ADDITION", "title": "추가",
                             "quantity": 1, "unitPrice": 10000}]}"""))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("adjustments[0].vatType"));
        }

        @Test
        @DisplayName("조정 항목 배열이 없으면 400 VALIDATION_FAILED를 반환한다")
        void rejectsMissingAdjustments() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);

            mockMvc.perform(preview(dealId, "{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("adjustments"));
        }

        @Test
        @DisplayName("이미 청구서를 보낸 거래는 409 INVOICE_ALREADY_ISSUED를 반환한다")
        void rejectsAlreadyIssued() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.PAYMENT_PENDING, null, 0);
            invoiceRepository.save(InvoiceFixture.invoice(dealId));

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVOICE_ALREADY_ISSUED"));
        }

        @Test
        @DisplayName("청구서를 건너뛴 거래는 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsSkippedDeal() throws Exception {
            Long dealId = saveDealWithTwoItems(DealStatus.WORK_COMPLETED, null, 0);
            dealRepository.findById(dealId).orElseThrow().skipInvoice(LocalDateTime.now());

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"WORK_COMPLETED", "PAYMENT_COMPLETED"}, mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("작업 완료나 입금 완료가 아닌 거래는 409 INVALID_DEAL_STATUS를 반환한다")
        void rejectsDealNotInvoiceable(DealStatus status) throws Exception {
            Long dealId = saveDealWithTwoItems(status, null, 0);

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_DEAL_STATUS"));
        }

        @Test
        @DisplayName("유효한 견적서가 없으면 404 RESOURCE_NOT_FOUND를 반환한다")
        void returns404WhenNoValidEstimate() throws Exception {
            Long dealId = saveDealWithoutEstimate(DealStatus.WORK_COMPLETED);

            mockMvc.perform(preview(dealId, "{\"adjustments\": []}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("다른 회원의 거래는 404 RESOURCE_NOT_FOUND를 반환한다")
        void returns404ForOthersDeal() throws Exception {
            Long othersDealId = saveDeal(saveBusiness(otherMemberId), DealStatus.WORK_COMPLETED, 160_000, 0);

            mockMvc.perform(preview(othersDealId, "{\"adjustments\": []}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("거래 ID가 숫자가 아니면 400 VALIDATION_FAILED를 반환하고 dealId 오류를 알려준다")
        void rejectsNonNumericDealId() throws Exception {
            mockMvc.perform(preview("abc", "{\"adjustments\": []}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[0].field").value("dealId"));
        }

        /** 에어컨 청소(부가세 별도 10만 원)와 출장비(부가세 해당 없음 5만 원)가 있는 견적서의 거래를 만든다. 합계는 16만 원이다. */
        private Long saveDealWithTwoItems(DealStatus status, LocalDate paymentDueDate, long depositAmount) {
            Business business = Business.create(memberId);
            ReflectionTestUtils.setField(business, "businessName", "깔끔클린");
            ReflectionTestUtils.setField(business, "representativeName", "박사장");
            ReflectionTestUtils.setField(business, "phone", "010-1234-5678");
            ReflectionTestUtils.setField(business, "bank", BankCode.KB);
            ReflectionTestUtils.setField(business, "accountNumber", "123456-78-901234");
            ReflectionTestUtils.setField(business, "accountHolder", "박사장");
            ReflectionTestUtils.setField(business, "registrationNumber", "123-45-67890");
            ReflectionTestUtils.setField(business, "businessAddress", "서울특별시 강남구 테헤란로 1");
            ReflectionTestUtils.setField(business, "businessType", "서비스업");
            ReflectionTestUtils.setField(business, "businessCategory", "청소");
            Long businessId = businessRepository.save(business).getBusinessId();

            Long dealId = dealRepository.save(DealFixture.deal(
                    businessId, "에어컨 청소", status, null, paymentDueDate, COMPLETED_AT)).getDealId();
            estimateRepository.save(EstimateFixture.estimateWithItems(dealId, "김고객", depositAmount,
                    EstimateItem.create(null, "에어컨 청소", BigDecimal.ONE, "대", new Money(100_000), VatType.EXCLUSIVE, 1),
                    EstimateItem.create(null, "출장비", BigDecimal.ONE, "식", new Money(50_000), VatType.NOT_APPLICABLE, 2)));
            return dealId;
        }

        private EstimateItem estimateItem(String name, long unitPrice) {
            return EstimateItem.create(null, name, BigDecimal.ONE, "식", new Money(unitPrice), VatType.NOT_APPLICABLE, 1);
        }

        private MockHttpServletRequestBuilder preview(Object dealId, String body) {
            return postJson(PATH, dealId, body);
        }
    }

    private MockHttpServletRequestBuilder postJson(String path, Object dealId, String body) {
        return post(path, dealId)
                .header(AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private String additionBody(VatType vatType, long unitPrice, String extraFields) {
        return """
                {"adjustments": [{"adjustmentType": "ADDITION", "title": "필터 교체",
                 "quantity": 1, "unitPrice": %d, "vatType": "%s"}]%s}""".formatted(unitPrice, vatType, extraFields);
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

    private Long saveDealWithoutEstimate(DealStatus status) {
        Deal deal = dealRepository.save(DealFixture.deal(saveBusiness(memberId), "에어컨 청소", status, null, null, COMPLETED_AT));
        return deal.getDealId();
    }

    private Long saveDealWithEstimate(DealStatus status, long supplyAmount, long vatAmount, LocalDate paymentDueDate) {
        return saveDealWithEstimate(memberId, status, supplyAmount, vatAmount, paymentDueDate);
    }

    private Long saveDealWithEstimate(
            Long memberId,
            DealStatus status,
            long supplyAmount,
            long vatAmount,
            LocalDate paymentDueDate
    ) {
        Long businessId = businessRepository.findAll().stream()
                .filter(business -> memberId.equals(business.getMemberId()))
                .findFirst()
                .map(Business::getBusinessId)
                .orElseGet(() -> saveBusiness(memberId));
        Deal deal = dealRepository.save(DealFixture.deal(businessId, "에어컨 청소", status, null, paymentDueDate, COMPLETED_AT));
        estimateRepository.save(EstimateFixture.estimateWithVat(deal.getDealId(), supplyAmount, vatAmount));
        return deal.getDealId();
    }

    private Estimate validEstimate(Long dealId) {
        return estimateRepository.findByDealIdAndStatusNot(dealId, EstimateStatus.CANCELED).orElseThrow();
    }
}
