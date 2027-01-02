package com.ownernote;

import com.ownernote.deal.controller.dto.CompleteWorkResponse;
import com.ownernote.deal.controller.dto.ConfirmWorkResponse;
import com.ownernote.deal.controller.dto.DealDetailResponse;
import com.ownernote.deal.controller.dto.DealListItem;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListResponse;
import com.ownernote.deal.controller.dto.ChangeWorkScheduleRequest;
import com.ownernote.deal.controller.dto.WorkCompletedUnpaidDealListResponse;
import com.ownernote.deal.controller.dto.WorkScheduleResponse;
import com.ownernote.deal.controller.dto.WorkInProgressDealListResponse;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.estimate.controller.dto.CreateDealRequest;
import com.ownernote.estimate.controller.dto.EstimateParseResult;
import com.ownernote.estimate.controller.dto.SharedDocumentResponse;
import com.ownernote.invoice.controller.dto.InvoiceContextPayment;
import com.ownernote.invoice.controller.dto.InvoiceContextResponse;
import com.ownernote.invoice.controller.dto.AdjustmentType;
import com.ownernote.invoice.controller.dto.InvoicePreviewItem;
import com.ownernote.invoice.controller.dto.InvoicePreviewResponse;
import com.ownernote.invoice.controller.dto.InvoiceResponse;
import com.ownernote.invoice.controller.dto.SendInvoiceResponse;
import com.ownernote.invoice.controller.dto.SkipInvoiceResponse;
import com.ownernote.deal.controller.dto.WorkProgressResponse;
import com.ownernote.payment.controller.dto.ChangePaymentDueDateRequest;
import com.ownernote.payment.controller.dto.PaymentChangeResponse;
import com.ownernote.payment.controller.dto.SettlementListResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiContractTests {
    private static final String DEALS_PATH = "/api/v1/deals";
    private static final String DEAL_DETAIL_PATH = DEALS_PATH + "/{dealId}";
    private static final String COMPLETE_WORK_PATH = DEAL_DETAIL_PATH + "/work/complete";
    private static final String SKIP_INVOICE_PATH = DEAL_DETAIL_PATH + "/invoice/skip";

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
        assertThat(json.at("/workScheduledDate").isNull()).isTrue();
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
    @DisplayName("받을 돈이 남은 거래는 작업 완료만 하고 청구 처리는 하지 않은 작업 완료 상태를 반환한다")
    void completeWorkBeforeInvoice() throws IOException {
        CompleteWorkResponse response = completeWorkExample("workCompleted");

        assertThat(response.status()).isEqualTo(DealStatus.WORK_COMPLETED);
        assertThat(response.remainingAmount()).isPositive();
    }

    @Test
    @DisplayName("작업 완료 전에 전액을 받은 거래는 작업 완료하면 바로 입금 완료가 된다")
    void completeWorkWhenFullyPaid() throws IOException {
        CompleteWorkResponse response = completeWorkExample("fullyPaid");

        assertThat(response.status()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        assertThat(response.remainingAmount()).isZero();
    }

    @Test
    @DisplayName("작업 완료는 요청 본문을 받지 않고 응답에 청구 처리 결과를 싣지 않는다")
    void completeWorkHasNoRequestBodyAndNoInvoiceSkipped() throws IOException {
        JsonNode operation = specification().path("paths").path(COMPLETE_WORK_PATH).path("post");

        assertThat(operation.has("requestBody")).isFalse();
        assertThat(specification().path("components").path("schemas").has("CompleteWorkRequest")).isFalse();
        assertThat(specification().path("components").path("schemas").path("CompleteWorkResponse")
                .path("properties").has("invoiceSkipped")).isFalse();
    }

    @Test
    @DisplayName("거래 목록은 정렬 값을 받지 않고 카드에 필요한 필드만 반환한다")
    void showCardFieldsWithoutClientSort() throws IOException {
        JsonNode operation = specification().path("paths").path(DEALS_PATH).path("get");
        assertThat(operation.path("parameters")).extracting(param -> param.path("name").asString())
                .containsExactly("month", "status");

        JsonNode all = example(DEALS_PATH, "get", "responses/200", "all");
        DealListResponse allDeals = mapper.treeToValue(all, DealListResponse.class);
        assertThat(allDeals.totalCount()).isEqualTo(all.path("totalCount").asInt());
        assertThat(allDeals.items()).extracting(DealListItem::dealId).containsExactly("312", "318");
        assertThat(allDeals.items().getFirst().statusChangedAt().toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-12-28T09:10:00+09:00").toInstant());
        assertThat(serialize(allDeals).at("/items/0").propertyNames())
                .containsExactlyInAnyOrder("dealId", "name", "status", "statusChangedAt", "customerName", "totalAmount");
    }

    @Test
    @DisplayName("전체 목록은 yyyy-MM 형식의 month로 조회하고 미래 월 요청은 400 예시로 안내한다")
    void listDealsByMonth() throws IOException {
        JsonNode month = specification().path("paths").path(DEALS_PATH).path("get").path("parameters").get(0);
        assertThat(month.path("name").asString()).isEqualTo("month");
        assertThat(month.path("required").asBoolean()).isFalse();
        assertThat(month.path("schema").path("pattern").asString()).isEqualTo("^\\d{4}-(0[1-9]|1[0-2])$");

        JsonNode futureMonth = example(DEALS_PATH, "get", "responses/400", "futureMonth");
        assertThat(futureMonth.at("/error/code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(futureMonth.at("/error/details/0/field").asString()).isEqualTo("month");
    }

    @Test
    @DisplayName("견적 확정 목록은 작업 예정일순으로 표시하고 일정 미정은 마지막에 둔다")
    void listConfirmedDealsByWorkSchedule() throws IOException {
        JsonNode json = example(DEALS_PATH + "/estimate-confirmed", "get", "responses/200", "example");
        EstimateConfirmedDealListResponse list = mapper.treeToValue(json, EstimateConfirmedDealListResponse.class);

        assertThat(list.totalCount()).isEqualTo(list.items().size());
        assertThat(list.items()).extracting(deal -> deal.dealId()).containsExactly("313", "311", "310");
        assertThat(list.items().getFirst().workScheduledDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(list.items()).extracting(deal -> deal.workScheduledDayOfWeek())
                .containsExactly(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, null);
        assertThat(list.items().getLast().workScheduledDate()).isNull();
    }

    @Test
    @DisplayName("작업 확정 응답은 거래 ID, 작업 중 상태, 작업 확정 일시만 보내고 금액은 보내지 않는다")
    void confirmWorkReturnsOnlyConfirmedWork() throws IOException {
        JsonNode json = example(DEAL_DETAIL_PATH + "/work/confirm", "post", "responses/200", "example");
        ConfirmWorkResponse response = mapper.treeToValue(json, ConfirmWorkResponse.class);

        assertThat(response.dealId()).isEqualTo("301");
        assertThat(response.status()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
        assertThat(response.workConfirmedAt().toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-12-27T18:10:00+09:00").toInstant());
        assertThat(json.has("receivedAmount")).isFalse();
        assertThat(json.has("remainingAmount")).isFalse();
    }

    @Test
    @DisplayName("작업 일정 변경은 작업 예정일만 주고받으며 응답에 견적서 ID를 보내지 않는다")
    void changeWorkScheduleDoesNotTouchEstimate() throws IOException {
        JsonNode request = example(DEAL_DETAIL_PATH + "/work-schedule", "patch", "requestBody", "example");
        JsonNode response = example(DEAL_DETAIL_PATH + "/work-schedule", "patch", "responses/200", "example");

        ChangeWorkScheduleRequest parsedRequest = mapper.treeToValue(request, ChangeWorkScheduleRequest.class);
        WorkScheduleResponse parsedResponse = mapper.treeToValue(response, WorkScheduleResponse.class);

        assertThat(parsedRequest.workScheduledDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(parsedResponse.dealId()).isEqualTo("301");
        assertThat(parsedResponse.workScheduledDate()).isEqualTo(parsedRequest.workScheduledDate());
        assertThat(response.has("estimateId")).isFalse();
    }

    @Test
    @DisplayName("작업 중 목록은 작업 예정일순으로 표시하고 일정 미정은 마지막에 둔다")
    void listInProgressDealsByWorkSchedule() throws IOException {
        JsonNode json = example(DEALS_PATH + "/work-in-progress", "get", "responses/200", "example");
        WorkInProgressDealListResponse list = mapper.treeToValue(json, WorkInProgressDealListResponse.class);

        assertThat(list.items()).extracting(deal -> deal.dealId()).containsExactly("301", "302", "308");
        assertThat(list.items().getFirst().workScheduledDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(list.items().getLast().workScheduledDate()).isNull();
    }

    @Test
    @DisplayName("작업 완료 목록은 입금 예정일의 D-day를 보내고 예정일이 없을 때만 미정으로 날짜와 D-day를 생략한다")
    void listWorkCompletedUnpaidDealsWithDDay() throws IOException {
        JsonNode json = example(DEALS_PATH + "/work-completed-unpaid", "get", "responses/200", "example");
        WorkCompletedUnpaidDealListResponse list = mapper.treeToValue(json, WorkCompletedUnpaidDealListResponse.class);

        assertThat(serialize(list)).isEqualTo(json);
        assertThat(list.items()).extracting(deal -> deal.dealId()).containsExactly("316", "319", "315", "320", "314");
        assertThat(list.items()).extracting(deal -> deal.paymentDueDateUndecided())
                .containsExactly(false, false, false, true, true);
        assertThat(list.items()).extracting(deal -> deal.dDay()).containsExactly(0, 2, 3, null, null);
        assertThat(list.items().get(1).status()).isEqualTo(DealStatus.WORK_COMPLETED);
        assertThat(list.items().get(1).paymentDueDate()).isNotNull();
        assertThat(list.items().get(3).status()).isEqualTo(DealStatus.WORK_COMPLETED);
        assertThat(list.items().get(3).paymentDueDate()).isNull();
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
        assertThat(serialize(prepaid)).isEqualTo(context);

        JsonNode preview = example(DEAL_DETAIL_PATH + "/invoice/preview", "post", "responses/200", "additionalCharge");
        InvoicePreviewResponse estimate = mapper.treeToValue(preview, InvoicePreviewResponse.class);
        assertThat(estimate.invoiceAmount()).isEqualTo(10_000L);
        assertThat(serialize(estimate)).isEqualTo(preview);

        JsonNode sent = example(DEAL_DETAIL_PATH + "/invoice", "post", "responses/200", "additionalCharge");
        SendInvoiceResponse issued = mapper.treeToValue(sent, SendInvoiceResponse.class);
        assertThat(issued.status()).isEqualTo(DealStatus.PAYMENT_PENDING);
        assertThat(issued.invoice()).isNotNull();
        assertThat(issued.invoice().receivedAmountAtIssue()).isEqualTo(prepaid.receivedAmount());
        assertThat(issued.invoice().remainingAmount()).isEqualTo(estimate.invoiceAmount());
        assertThat(issued.invoice().payments().getFirst().amount()).isEqualTo(160_000L);
    }

    @Test
    @DisplayName("청구서 미리보기 응답 예시는 품목 금액과 합계가 맞고 DTO와 같은 모양이다")
    void invoicePreviewExamplesAreConsistent() throws IOException {
        for (String name : new String[]{"example", "additionalCharge"}) {
            JsonNode json = example(DEAL_DETAIL_PATH + "/invoice/preview", "post", "responses/200", name);
            InvoicePreviewResponse preview = mapper.treeToValue(json, InvoicePreviewResponse.class);

            assertThat(serialize(preview)).isEqualTo(json);
            assertThat(preview.totalAmount()).isEqualTo(preview.supplyAmount() + preview.vatAmount());
            assertThat(preview.invoiceAmount()).isEqualTo(preview.totalAmount() - preview.receivedAmount());
            assertThat(preview.items().stream()
                    .mapToLong(item -> item.adjustmentType() == AdjustmentType.DEDUCTION ? -item.supplyAmount() : item.supplyAmount())
                    .sum())
                    .isEqualTo(preview.supplyAmount());
            assertThat(preview.items().stream()
                    .filter(item -> item.adjustmentType() == AdjustmentType.DEDUCTION)
                    .mapToLong(item -> item.supplyAmount() + item.vatAmount())
                    .sum())
                    .isEqualTo(preview.deductionAmount());
        }
    }

    @Test
    @DisplayName("청구서 작성 데이터의 입금 내역은 받은 돈과 맞고 계약금 충당액이 입금액을 넘지 않는다")
    void invoiceContextPaymentsMatchReceivedAmount() throws IOException {
        for (String name : new String[]{"example", "prepaid"}) {
            JsonNode json = example(DEAL_DETAIL_PATH + "/invoice-context", "get", "responses/200", name);
            InvoiceContextResponse context = mapper.treeToValue(json, InvoiceContextResponse.class);

            assertThat(serialize(context)).isEqualTo(json);
            assertThat(context.payments().stream().mapToLong(InvoiceContextPayment::amount).sum())
                    .isEqualTo(context.receivedAmount());
            assertThat(context.payments()).allSatisfy(payment ->
                    assertThat(payment.depositCoveredAmount()).isLessThanOrEqualTo(payment.amount()));
        }
    }

    @Test
    @DisplayName("청구 건너뜀 여부는 청구서 처리 enum 없이 필수 boolean으로 내려주고 청구서 발송 응답에는 싣지 않는다")
    void exposeInvoiceSkippedAsRequiredBoolean() throws IOException {
        JsonNode schemas = specification().path("components").path("schemas");

        assertThat(schemas.has("InvoiceAction")).isFalse();
        for (String name : List.of("DealDetailResponse", "WorkProgressResponse", "PaymentChangeResponse", "SettlementListItem")) {
            JsonNode schema = schemas.path(name);
            assertThat(schema.path("properties").path("invoiceSkipped").path("type").asString()).isEqualTo("boolean");
            assertThat(schema.path("properties").has("invoiceAction")).isFalse();
            assertThat(schema.path("required")).extracting(JsonNode::asString).contains("invoiceSkipped");
        }
        assertThat(schemas.path("SendInvoiceResponse").path("properties").has("invoiceAction")).isFalse();
        assertThat(schemas.path("SendInvoiceResponse").path("properties").has("invoiceSkipped")).isFalse();
    }

    @Test
    @DisplayName("청구서를 건너뛴 거래의 입금 변경 응답 예시는 invoiceSkipped가 true이고 청구서를 보낸 거래의 상세는 false다")
    void showInvoiceSkippedInExamples() throws IOException {
        String paymentPath = DEAL_DETAIL_PATH + "/payments/{paymentId}";

        PaymentChangeResponse updated = mapper.treeToValue(
                example(paymentPath, "patch", "responses/200", "example"), PaymentChangeResponse.class);
        WorkProgressResponse deleted = mapper.treeToValue(
                example(paymentPath, "delete", "responses/200", "example"), WorkProgressResponse.class);
        DealDetailResponse detail = mapper.treeToValue(
                example(DEAL_DETAIL_PATH, "get", "responses/200", "invoiceSent"), DealDetailResponse.class);

        assertThat(updated.invoiceSkipped()).isTrue();
        assertThat(deleted.invoiceSkipped()).isTrue();
        assertThat(detail.invoiceSkipped()).isFalse();
    }

    @Test
    @DisplayName("청구 건너뛰기는 요청 본문 없이 청구/입금대기 상태와 건너뜀 여부를 반환한다")
    void skipInvoiceHasNoRequestBodyAndReturnsSkipped() throws IOException {
        JsonNode operation = specification().path("paths").path(SKIP_INVOICE_PATH).path("post");
        JsonNode json = example(SKIP_INVOICE_PATH, "post", "responses/200", "example");
        SkipInvoiceResponse response = mapper.treeToValue(json, SkipInvoiceResponse.class);

        assertThat(operation.has("requestBody")).isFalse();
        assertThat(response.status()).isEqualTo(DealStatus.PAYMENT_PENDING);
        assertThat(response.invoiceSkipped()).isTrue();
        assertThat(serialize(response)).isEqualTo(json);
    }

    @ParameterizedTest
    @ValueSource(strings = {"example", "zero", "additionalCharge", "withVat"})
    @DisplayName("청구서 발송 응답 예시는 항상 청구서를 담고 금액 규칙을 지킨다")
    void sendInvoiceExamplesFollowAmountRules(String exampleName) throws IOException {
        JsonNode json = example(DEAL_DETAIL_PATH + "/invoice", "post", "responses/200", exampleName);
        SendInvoiceResponse response = mapper.treeToValue(json, SendInvoiceResponse.class);
        InvoiceResponse invoice = response.invoice();

        assertThat(invoice).isNotNull();
        assertThat(invoice.totalAmount()).isEqualTo(invoice.supplyAmount() + invoice.vatAmount());
        assertThat(invoice.invoiceAmount()).isEqualTo(invoice.totalAmount() - invoice.receivedAmountAtIssue());
        assertThat(invoice.invoiceNumber()).isEqualTo("I-20261228-" + response.dealId());
        assertThat(invoice.adjustments()).allSatisfy(adjustment ->
                assertThat(adjustment.amount()).isEqualTo(adjustment.supplyAmount() + adjustment.vatAmount()));
        assertThat(response.status()).isEqualTo(invoice.invoiceAmount() == 0 ? DealStatus.PAYMENT_COMPLETED : DealStatus.PAYMENT_PENDING);
        assertThat(specification().at("/components/schemas/SendInvoiceResponse/required").toString()).contains("invoice");
    }

    @Test
    @DisplayName("청구서 발송 응답 예시에서 청구서의 공급가액과 세액은 견적서 값에 조정 항목을 더하고 뺀 값이다")
    void sendInvoiceWithVatExampleMatchesFigmaAmounts() throws IOException {
        JsonNode json = example(DEAL_DETAIL_PATH + "/invoice", "post", "responses/200", "withVat");
        InvoiceResponse invoice = mapper.treeToValue(json, SendInvoiceResponse.class).invoice();

        assertThat(invoice.totalAmount()).isEqualTo(850_000L);
        assertThat(invoice.invoiceAmount()).isEqualTo(550_000L);
        assertThat(invoice.adjustments().getFirst().supplyAmount()).isEqualTo(45_455L);
        assertThat(invoice.adjustments().getFirst().vatAmount()).isEqualTo(4_545L);
    }

    private CompleteWorkResponse completeWorkExample(String name) throws IOException {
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
