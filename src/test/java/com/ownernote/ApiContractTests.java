package com.ownernote;

import com.ownernote.deal.controller.dto.CompleteWorkRequest;
import com.ownernote.deal.controller.dto.CompleteWorkResponse;
import com.ownernote.deal.controller.dto.DealDetailResponse;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.controller.dto.WorkCompletionInvoiceChoice;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.estimate.controller.dto.CreateDealRequest;
import com.ownernote.estimate.controller.dto.EstimateParseResult;
import com.ownernote.estimate.controller.dto.SharedDocumentResponse;
import com.ownernote.invoice.controller.dto.InvoiceAction;
import com.ownernote.invoice.controller.dto.InvoiceContextResponse;
import com.ownernote.invoice.controller.dto.InvoicePreviewResponse;
import com.ownernote.invoice.controller.dto.SendInvoiceResponse;
import com.ownernote.payment.controller.dto.ChangePaymentDueDateRequest;
import com.ownernote.payment.controller.dto.SettlementListResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ApiContractTests {
    private static final String DEALS_PATH = "/api/v1/deals";
    private static final String DEAL_DETAIL_PATH = DEALS_PATH + "/{dealId}";
    private static final String COMPLETE_WORK_PATH = DEAL_DETAIL_PATH + "/work/complete";

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    @DisplayName("고객 정보가 없는 견적은 선택 항목을 생략하고 이번 견적의 공급자 정보만 보낸다")
    void omitOptionalEstimateFields() throws IOException {
        JsonNode request = example("/api/v1/deals", "post", "requestBody", "withoutCustomer");
        JsonNode json = serialize(mapper.treeToValue(request, CreateDealRequest.class));

        assertThat(json).isEqualTo(request);
        assertThat(json.has("customer")).isFalse();
        assertThat(json.path("supplier").has("registrationNumber")).isFalse();
    }

    @Test
    @DisplayName("AI 정리 결과에서 확인할 수 없는 값은 null로 유지한다")
    void keepUnknownParseFields() throws IOException {
        JsonNode response = example("/api/v1/estimates/parse", "post", "responses/200", "partialResult");
        JsonNode json = serialize(mapper.treeToValue(response, EstimateParseResult.class));

        assertThat(json).isEqualTo(response);
        assertThat(json.at("/workSchedule/time").isNull()).isTrue();
    }

    @Test
    @DisplayName("입금 예정일을 해제할 때는 날짜 필드를 null로 보낸다")
    void clearPaymentDueDate() {
        JsonNode json = serialize(new ChangePaymentDueDateRequest(null));

        assertThat(json.path("paymentDueDate").isNull()).isTrue();
    }

    @Test
    @DisplayName("공유 청구서는 발송 당시 청구금액과 추가 입금 후 남은 돈을 구분한다")
    void distinguishInvoiceAmountFromRemainingAmount() throws IOException {
        JsonNode response = example("/api/v1/shared/{shareToken}", "get", "responses/200", "partiallyPaid");
        SharedDocumentResponse document = mapper.treeToValue(response, SharedDocumentResponse.class);

        assertThat(document.invoice().invoiceAmount()).isEqualTo(120_000L);
        assertThat(document.invoice().remainingAmount()).isEqualTo(70_000L);
        assertThat(document.invoice().payments()).hasSize(2);
        JsonNode invoice = serialize(document).path("invoice");
        assertThat(invoice.path("payments")).isEqualTo(response.at("/invoice/payments"));
        assertThat(invoice.path("remainingAmount").asLong()).isEqualTo(70_000L);
        assertThat(OffsetDateTime.parse(invoice.path("sendRequestedAt").asString()).toInstant())
                .isEqualTo(OffsetDateTime.parse(response.at("/invoice/sendRequestedAt").asString()).toInstant());
    }

    @Test
    @DisplayName("청구서 없이 넘어가면 한 요청에서 작업 완료와 청구 건너뛰기를 반환한다")
    void completeWorkAndSkipInvoice() throws IOException {
        CompleteWorkResponse response = completeWorkExample("skip", WorkCompletionInvoiceChoice.SKIP_INVOICE);

        assertThat(response.status()).isEqualTo(DealStatus.PAYMENT_PENDING);
        assertThat(response.invoiceAction()).isEqualTo(InvoiceAction.SKIPPED);
        assertThat(response.remainingAmount()).isPositive();
    }

    @Test
    @DisplayName("청구서 작성을 선택하면 청구 처리 없이 작업 완료 상태를 반환한다")
    void completeWorkBeforeWritingInvoice() throws IOException {
        CompleteWorkResponse response = completeWorkExample("prepare", WorkCompletionInvoiceChoice.PREPARE_INVOICE);

        assertThat(response.status()).isEqualTo(DealStatus.WORK_COMPLETED);
        assertThat(serialize(response).has("invoiceAction")).isFalse();
    }

    @Test
    @DisplayName("전액을 받았다면 작업 완료와 함께 거래를 종료한다")
    void closeAlreadyPaidDeal() throws IOException {
        CompleteWorkResponse response = completeWorkExample("paid", WorkCompletionInvoiceChoice.ALREADY_PAID);

        assertThat(response.status()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        assertThat(response.invoiceAction()).isEqualTo(InvoiceAction.NOT_REQUIRED);
        assertThat(response.remainingAmount()).isZero();
        assertThat(response.fullyPaidAt()).isNotNull();
    }

    @Test
    @DisplayName("거래 목록은 정렬 값을 받지 않고 단계의 날짜를 마지막 수정 시각과 구분한다")
    void showStatusDateWithoutClientSort() throws IOException {
        JsonNode operation = specification().path("paths").path(DEALS_PATH).path("get");
        assertThat(operation.path("parameters")).extracting(param -> param.path("name").asString())
                .containsExactly("view", "status", "page", "size");

        JsonNode all = example(DEALS_PATH, "get", "responses/200", "all");
        DealListResponse allDeals = mapper.treeToValue(all, DealListResponse.class);
        assertThat(allDeals.items().getFirst().viewCount()).isEqualTo(2);

        JsonNode scheduled = example(DEALS_PATH, "get", "responses/200", "example");
        DealListResponse list = mapper.treeToValue(scheduled, DealListResponse.class);
        var deal = list.items().getFirst();
        assertThat(deal.statusDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(deal.updatedAt().toLocalDate()).isEqualTo(LocalDate.of(2026, 12, 27));

        JsonNode unset = example(DEALS_PATH, "get", "responses/200", "unsetWorkDate");
        DealListResponse unsetList = mapper.treeToValue(unset, DealListResponse.class);
        assertThat(serialize(unsetList).at("/items/0").has("statusDate")).isFalse();
    }

    @Test
    @DisplayName("같은 확정 거래도 전체 목록과 견적 확정 화면에서 서로 다른 순서로 표시한다")
    void distinguishAllAndConfirmedListOrder() throws IOException {
        JsonNode all = example(DEALS_PATH, "get", "responses/200", "allConfirmed");
        JsonNode confirmed = example(DEALS_PATH, "get", "responses/200", "confirmed");
        DealListResponse byActivity = mapper.treeToValue(all, DealListResponse.class);
        DealListResponse bySchedule = mapper.treeToValue(confirmed, DealListResponse.class);

        assertThat(byActivity.items()).extracting(deal -> deal.dealId()).containsExactly("310", "311", "313");
        assertThat(bySchedule.items()).extracting(deal -> deal.dealId()).containsExactly("313", "311", "310");
        assertThat(bySchedule.items().getLast().workScheduledAt()).isNull();
    }

    @Test
    @DisplayName("작업 완료 목록에서 청구 전은 입금 예정일을 정해도 입금 대기 뒤에 표시한다")
    void placeUnbilledDealsAfterPaymentPendingDeals() throws IOException {
        JsonNode json = example(DEALS_PATH, "get", "responses/200", "workCompleted");
        DealListResponse list = mapper.treeToValue(json, DealListResponse.class);

        assertThat(list.items()).extracting(deal -> deal.dealId()).containsExactly("316", "315", "314", "319");
        assertThat(list.items().get(2).paymentDueDate()).isNull();
        assertThat(list.items().getLast().status()).isEqualTo(DealStatus.WORK_COMPLETED);
        assertThat(list.items().getLast().paymentDueDate()).isEqualTo(list.items().getFirst().paymentDueDate());
    }

    @Test
    @DisplayName("홈은 견적 확정, 오늘 작업, 청구 전 건수를 각각 반환한다")
    void showHomeDealCounts() throws IOException {
        JsonNode json = example(DEALS_PATH + "/summary", "get", "responses/200", "example");
        DealSummaryResponse summary = mapper.treeToValue(json, DealSummaryResponse.class);

        assertThat(summary.estimateConfirmedCount()).isEqualTo(2);
        assertThat(serialize(summary)).isEqualTo(json);
        assertThat(summary.workInProgressScheduledTodayCount()).isEqualTo(1);
        assertThat(summary.workCompletedBeforeInvoiceCount()).isEqualTo(1);
        assertThat(summary.workCompletedOrPaymentPendingCount()).isEqualTo(summary.paymentPendingCount() + summary.workCompletedBeforeInvoiceCount());
    }

    @Test
    @DisplayName("정산 탭이나 페이지를 바꿔도 탭별 전체 건수와 월 통계를 유지한다")
    void preserveSettlementCountsAcrossTabsAndPages() throws IOException {
        String path = "/api/v1/settlements";
        SettlementListResponse all = mapper.treeToValue(
                example(path, "get", "responses/200", "example"), SettlementListResponse.class);
        SettlementListResponse secondPage = mapper.treeToValue(
                example(path, "get", "responses/200", "secondPage"), SettlementListResponse.class);
        SettlementListResponse today = mapper.treeToValue(
                example(path, "get", "responses/200", "today"), SettlementListResponse.class);
        SettlementListResponse empty = mapper.treeToValue(
                example(path, "get", "responses/200", "empty"), SettlementListResponse.class);

        assertThat(all.totalCount()).isEqualTo(5);
        assertThat(all.items()).hasSize(2);
        assertThat(secondPage.totalCount()).isEqualTo(all.totalCount());
        assertThat(secondPage.totalRemainingAmount()).isEqualTo(all.totalRemainingAmount());
        assertThat(today.totalCount()).isEqualTo(1);
        assertThat(today.dueCounts()).isEqualTo(all.dueCounts()).isEqualTo(secondPage.dueCounts());
        assertThat(today.dueCounts().todayCount()).isEqualTo(today.totalCount());
        assertThat(empty.items()).isEmpty();
        assertThat(empty.monthlyReceivedAmount()).isEqualTo(all.monthlyReceivedAmount());
        assertThat(empty.monthlyCompletedDealCount()).isEqualTo(all.monthlyCompletedDealCount());
    }

    @Test
    @DisplayName("정산 이번 주 탭에는 오늘을 포함하고 다음 페이지에도 전체 집계를 반환한다")
    void includeTodayInThisWeekSettlements() throws IOException {
        String path = "/api/v1/settlements";
        SettlementListResponse today = mapper.treeToValue(
                example(path, "get", "responses/200", "today"), SettlementListResponse.class);
        SettlementListResponse week = mapper.treeToValue(
                example(path, "get", "responses/200", "thisWeek"), SettlementListResponse.class);
        SettlementListResponse next = mapper.treeToValue(
                example(path, "get", "responses/200", "weekPageTwo"), SettlementListResponse.class);

        assertThat(week.items()).contains(today.items().getFirst());
        assertThat(week.totalCount()).isEqualTo(3);
        assertThat(week.totalRemainingAmount()).isEqualTo(330_000L);
        assertThat(week.dueCounts()).isEqualTo(today.dueCounts()).isEqualTo(next.dueCounts());
        assertThat(week.dueCounts().thisWeekCount()).isEqualTo(week.totalCount());
        assertThat(next.totalCount()).isEqualTo(week.totalCount());
        assertThat(next.totalRemainingAmount()).isEqualTo(week.totalRemainingAmount());
        assertThat(next.items()).extracting(deal -> deal.paymentDueDate()).containsExactly(LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("거래 상세에서 첫 견적 발송 시각과 발행한 청구서의 조정 항목을 반환한다")
    void showEstimateSendTimeAndInvoice() throws IOException {
        JsonNode sent = example(DEAL_DETAIL_PATH, "get", "responses/200", "invoiceSent");
        DealDetailResponse detail = mapper.treeToValue(sent, DealDetailResponse.class);

        assertThat(detail.sendRequestedAt().toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-12-27T18:00:00+09:00").toInstant());
        assertThat(detail.invoice().invoiceId()).isEqualTo(detail.invoiceId());
        assertThat(detail.invoice().adjustments()).hasSize(1);
        assertThat(detail.invoice().adjustments().getFirst().amount()).isEqualTo(10_000L);

        JsonNode before = example(DEAL_DETAIL_PATH, "get", "responses/200", "example");
        DealDetailResponse beforeIssue = mapper.treeToValue(before, DealDetailResponse.class);
        assertThat(serialize(beforeIssue).has("invoice")).isFalse();
    }

    @Test
    @DisplayName("전액 선불 거래의 추가 청구는 기존 입금을 유지하고 받은 돈을 뺀 잔액만 청구한다")
    void chargeOnlyAdditionalAmountForPrepaidDeal() throws IOException {
        JsonNode context = example(DEAL_DETAIL_PATH + "/invoice-context", "get", "responses/200", "prepaid");
        InvoiceContextResponse prepaid = mapper.treeToValue(context, InvoiceContextResponse.class);
        assertThat(prepaid.receivedAmount()).isEqualTo(160_000L);
        assertThat(prepaid.remainingAmount()).isZero();

        JsonNode preview = example(DEAL_DETAIL_PATH + "/invoice/preview", "post", "responses/200", "additionalCharge");
        InvoicePreviewResponse estimate = mapper.treeToValue(preview, InvoicePreviewResponse.class);
        assertThat(estimate.invoiceAmount()).isEqualTo(10_000L);

        JsonNode sent = example(DEAL_DETAIL_PATH + "/invoice", "post", "responses/200", "additionalCharge");
        SendInvoiceResponse issued = mapper.treeToValue(sent, SendInvoiceResponse.class);
        assertThat(issued.status()).isEqualTo(DealStatus.PAYMENT_PENDING);
        assertThat(issued.invoiceAction()).isEqualTo(InvoiceAction.SENT);
        assertThat(issued.invoice().receivedAmountAtIssue()).isEqualTo(prepaid.receivedAmount());
        assertThat(issued.invoice().remainingAmount()).isEqualTo(estimate.invoiceAmount());
        assertThat(issued.invoice().payments().getFirst().amount()).isEqualTo(160_000L);
    }

    private CompleteWorkResponse completeWorkExample(String name, WorkCompletionInvoiceChoice choice) throws IOException {
        JsonNode request = example(COMPLETE_WORK_PATH, "post", "requestBody", name);
        assertThat(serialize(new CompleteWorkRequest(choice))).isEqualTo(request);

        JsonNode json = example(COMPLETE_WORK_PATH, "post", "responses/200", name);
        CompleteWorkResponse response = mapper.treeToValue(json, CompleteWorkResponse.class);
        assertThat(response.workCompletedAt()).isNotNull();
        return response;
    }

    private JsonNode serialize(Object dto) {
        return mapper.readTree(mapper.writeValueAsBytes(dto));
    }

    private JsonNode example(String path, String method, String body, String name) throws IOException {
        return specification().path("paths").path(path).path(method)
                .at("/" + body + "/content/application~1json/examples/" + name + "/value");
    }

    private JsonNode specification() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/static/openapi/ownernote-v1.json")) {
            return mapper.readTree(stream);
        }
    }
}
