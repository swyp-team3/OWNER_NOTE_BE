package com.ownernote.invoice.controller.dto;

import com.ownernote.global.domain.VatType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceRequestValidationTest {

    private static final long MAX_UNIT_PRICE = 9_007_199_254_740_991L;

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private final JsonMapper mapper = JsonMapper.builder().build();

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    @DisplayName("API 명세의 요청 예시는 모두 검증을 통과한다")
    void acceptsSpecificationExamples() throws Exception {
        JsonNode examples = specification().path("paths").path("/api/v1/deals/{dealId}/invoice").path("post")
                .at("/requestBody/content/application~1json/examples");

        assertThat(examples.isEmpty()).isFalse();
        for (JsonNode example : examples) {
            assertThat(invalidFields(mapper.treeToValue(example.path("value"), SendInvoiceRequest.class))).isEmpty();
        }
    }

    @Test
    @DisplayName("조정 항목 없이도 보낼 수 있다")
    void acceptsRequestWithoutAdjustments() {
        assertThat(invalidFields(new SendInvoiceRequest(List.of(), null, null))).isEmpty();
    }

    @Test
    @DisplayName("필수 항목이 빠진 요청은 빠진 항목을 모두 알려준다")
    void rejectsMissingRequiredFields() {
        assertThat(invalidFields(new SendInvoiceRequest(null, null, null)))
                .containsExactly("adjustments");
        assertThat(invalidFields(sendWith(new InvoiceAdjustmentRequest(null, null, null, null, null, null, null))))
                .containsExactly(
                        "adjustments[0].adjustmentType", "adjustments[0].quantity",
                        "adjustments[0].title", "adjustments[0].unitPrice", "adjustments[0].vatType");
    }

    @Test
    @DisplayName("조정 항목 목록에 null을 넣을 수 없다")
    void rejectsNullAdjustmentItem() {
        List<InvoiceAdjustmentRequest> adjustments = new ArrayList<>();
        adjustments.add(null);

        assertThat(invalidFields(new SendInvoiceRequest(adjustments, null, null))).hasSize(1);
    }

    @ParameterizedTest
    @DisplayName("조정 항목명은 비어 있거나 공백만 있을 수 없다")
    @ValueSource(strings = {"", " "})
    void rejectsBlankTitle(String title) {
        assertThat(invalidFields(sendWith(adjustment(title, "사유", "1", 10_000L)))).containsExactly("adjustments[0].title");
    }

    @Test
    @DisplayName("조정 항목명이 100자를 넘으면 거절하고 100자까지는 받는다")
    void limitsTitleLength() {
        assertThat(invalidFields(sendWith(adjustment("가".repeat(101), null, "1", 10_000L))))
                .containsExactly("adjustments[0].title");
        assertThat(invalidFields(sendWith(adjustment("가".repeat(100), null, "1", 10_000L)))).isEmpty();
    }

    @Test
    @DisplayName("조정 사유는 생략할 수 있지만 보낸다면 공백만 있거나 500자를 넘을 수 없다")
    void validatesReason() {
        assertThat(invalidFields(sendWith(adjustment("필터", null, "1", 10_000L)))).isEmpty();
        assertThat(invalidFields(sendWith(adjustment("필터", " ", "1", 10_000L)))).containsExactly("adjustments[0].reason");
        assertThat(invalidFields(sendWith(adjustment("필터", "가".repeat(501), "1", 10_000L))))
                .containsExactly("adjustments[0].reason");
        assertThat(invalidFields(sendWith(adjustment("필터", "가".repeat(500), "1", 10_000L)))).isEmpty();
    }

    @Test
    @DisplayName("수량 단위는 생략할 수 있지만 보낸다면 공백만 있거나 20자를 넘을 수 없다")
    void validatesUnit() {
        assertThat(invalidFields(sendWith(adjustmentWithUnit(null)))).isEmpty();
        assertThat(invalidFields(sendWith(adjustmentWithUnit("개")))).isEmpty();
        assertThat(invalidFields(sendWith(adjustmentWithUnit("가".repeat(20))))).isEmpty();
        assertThat(invalidFields(sendWith(adjustmentWithUnit(" ")))).containsExactly("adjustments[0].unit");
        assertThat(invalidFields(sendWith(adjustmentWithUnit("가".repeat(21))))).containsExactly("adjustments[0].unit");
    }

    @ParameterizedTest
    @DisplayName("수량은 0보다 커야 하고 소수 한 자리까지만 받는다")
    @ValueSource(strings = {"0", "-1", "1.25", "10000000000"})
    void rejectsInvalidQuantity(String quantity) {
        assertThat(invalidFields(sendWith(adjustment("필터", null, quantity, 10_000L))))
                .containsExactly("adjustments[0].quantity");
    }

    @ParameterizedTest
    @DisplayName("수량은 0보다 큰 소수 한 자리까지 받는다")
    @ValueSource(strings = {"0.1", "1", "2.5", "999999999.9"})
    void acceptsValidQuantity(String quantity) {
        assertThat(invalidFields(sendWith(adjustment("필터", null, quantity, 10_000L)))).isEmpty();
    }

    @Test
    @DisplayName("단가는 0원 이상이고 명세의 최댓값을 넘을 수 없다")
    void validatesUnitPrice() {
        assertThat(invalidFields(sendWith(adjustment("필터", null, "1", -1L)))).containsExactly("adjustments[0].unitPrice");
        assertThat(invalidFields(sendWith(adjustment("필터", null, "1", MAX_UNIT_PRICE + 1))))
                .containsExactly("adjustments[0].unitPrice");
        assertThat(invalidFields(sendWith(adjustment("필터", null, "1", 0L)))).isEmpty();
        assertThat(invalidFields(sendWith(adjustment("필터", null, "1", MAX_UNIT_PRICE)))).isEmpty();
    }

    @Test
    @DisplayName("고객 전달 내용은 생략할 수 있지만 보낸다면 공백만 있거나 1000자를 넘을 수 없다")
    void validatesCustomerNote() {
        assertThat(invalidFields(new SendInvoiceRequest(List.of(), null, null))).isEmpty();
        assertThat(invalidFields(new SendInvoiceRequest(List.of(), null, " "))).containsExactly("customerNote");
        assertThat(invalidFields(new SendInvoiceRequest(List.of(), null, "가".repeat(1001))))
                .containsExactly("customerNote");
        assertThat(invalidFields(new SendInvoiceRequest(List.of(), LocalDate.of(2026, 12, 31), "가".repeat(1000))))
                .isEmpty();
    }

    private static SendInvoiceRequest sendWith(InvoiceAdjustmentRequest adjustment) {
        return new SendInvoiceRequest(List.of(adjustment), null, null);
    }

    private static InvoiceAdjustmentRequest adjustmentWithUnit(String unit) {
        return new InvoiceAdjustmentRequest(
                AdjustmentType.ADDITION, "필터", null, BigDecimal.ONE, unit, 10_000L, VatType.NOT_APPLICABLE);
    }

    private static InvoiceAdjustmentRequest adjustment(String title, String reason, String quantity, Long unitPrice) {
        return new InvoiceAdjustmentRequest(AdjustmentType.ADDITION, title, reason, new BigDecimal(quantity), null, unitPrice, VatType.NOT_APPLICABLE);
    }

    private List<String> invalidFields(Object request) {
        return validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .sorted()
                .toList();
    }

    private JsonNode specification() throws IOException {
        try (InputStream stream = getClass().getResourceAsStream("/static/openapi/ownernote-v1.json")) {
            return mapper.readTree(stream);
        }
    }
}
