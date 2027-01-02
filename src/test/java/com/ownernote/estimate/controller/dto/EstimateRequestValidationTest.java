package com.ownernote.estimate.controller.dto;

import com.ownernote.estimate.domain.SendChannel;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EstimateRequestValidationTest {

    private static final String REQUIRED_ESTIMATE = """
            "title": "에어컨 청소",
            "items": [{"name": "벽걸이", "quantity": 1, "unitPrice": 80000, "vatType": "INCLUSIVE"}]""";
    private static final String CREATE = "{" + REQUIRED_ESTIMATE + """
            , "depositType": "NONE", "channel": "SMS", "message": "견적서 보내드려요"}""";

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

    @ParameterizedTest
    @DisplayName("API 명세의 요청 예시는 모두 검증을 통과한다")
    @CsvSource({
            "/api/v1/estimates/preview, post, EstimatePreviewRequest",
            "/api/v1/deals, post, CreateDealRequest",
            "/api/v1/deals/{dealId}/estimate, patch, UpdateEstimateRequest",
            "/api/v1/deals/{dealId}/estimate-send-requests, post, ResendEstimateRequest",
            "/api/v1/deals/{dealId}/estimate/confirm, post, EstimateReferenceRequest",
            "/api/v1/shared/{shareToken}/views, post, EstimateReferenceRequest",
            "/api/v1/shared/{shareToken}/accept, post, EstimateReferenceRequest"
    })
    void acceptsSpecificationExamples(String path, String method, String type) throws Exception {
        Class<?> requestType = Class.forName(getClass().getPackageName() + "." + type);
        JsonNode examples = specification().path("paths").path(path).path(method)
                .at("/requestBody/content/application~1json/examples");

        assertThat(examples.isEmpty()).isFalse();
        for (JsonNode example : examples) {
            assertThat(invalidFields(mapper.treeToValue(example.path("value"), requestType))).isEmpty();
        }
    }

    @Test
    @DisplayName("선택 항목을 생략해도 첫 발송 요청을 보낼 수 있다")
    void acceptsCreateRequestWithoutOptionalFields() {
        assertThat(invalidFields(CREATE, CreateDealRequest.class)).isEmpty();
    }

    @Test
    @DisplayName("필수 항목이 빠진 요청은 빠진 항목을 모두 알려준다")
    void rejectsMissingRequiredFields() {
        assertThat(invalidFields("{}", EstimatePreviewRequest.class))
                .containsExactly("depositType", "items", "title");
        assertThat(invalidFields("{}", CreateDealRequest.class))
                .containsExactly("channel", "depositType", "items", "message", "title");
        assertThat(invalidFields("{}", UpdateEstimateRequest.class))
                .containsExactly("depositType", "estimateId", "items", "title");
        assertThat(invalidFields("{}", ResendEstimateRequest.class))
                .containsExactly("channel", "estimateId", "message");
        assertThat(invalidFields("{}", EstimateReferenceRequest.class)).containsExactly("estimateId");
    }

    @ParameterizedTest
    @DisplayName("견적서 ID에는 공백을 넣을 수 없다")
    @ValueSource(strings = {"", " ", "4 01"})
    void rejectsBlankEstimateId(String estimateId) {
        assertThat(invalidFields(new EstimateReferenceRequest(estimateId))).containsExactly("estimateId");
    }

    @ParameterizedTest
    @DisplayName("품목의 필수값과 수량·단가 범위를 검증한다")
    @CsvSource(delimiter = '|', value = {
            "{\"quantity\": 1, \"unitPrice\": 0, \"vatType\": \"INCLUSIVE\"}                                     | items[0].name",
            "{\"name\": \" \", \"quantity\": 1, \"unitPrice\": 0, \"vatType\": \"INCLUSIVE\"}                    | items[0].name",
            "{\"name\": \"청소\", \"unitPrice\": 0, \"vatType\": \"INCLUSIVE\"}                                  | items[0].quantity",
            "{\"name\": \"청소\", \"quantity\": 0, \"unitPrice\": 0, \"vatType\": \"INCLUSIVE\"}                 | items[0].quantity",
            "{\"name\": \"청소\", \"quantity\": 1.25, \"unitPrice\": 0, \"vatType\": \"INCLUSIVE\"}              | items[0].quantity",
            "{\"name\": \"청소\", \"quantity\": 1000000000, \"unitPrice\": 0, \"vatType\": \"INCLUSIVE\"}        | items[0].quantity",
            "{\"name\": \"청소\", \"quantity\": 1, \"vatType\": \"INCLUSIVE\"}                                   | items[0].unitPrice",
            "{\"name\": \"청소\", \"quantity\": 1, \"unitPrice\": -1, \"vatType\": \"INCLUSIVE\"}                | items[0].unitPrice",
            "{\"name\": \"청소\", \"quantity\": 1, \"unitPrice\": 9007199254740992, \"vatType\": \"INCLUSIVE\"}  | items[0].unitPrice",
            "{\"name\": \"청소\", \"quantity\": 1, \"unitPrice\": 0, \"unit\": \" \", \"vatType\": \"INCLUSIVE\"} | items[0].unit",
            "{\"name\": \"청소\", \"quantity\": 1, \"unitPrice\": 0} | items[0].vatType"
    })
    void rejectsInvalidItem(String item, String field) {
        assertThat(invalidFields(previewWith(item), EstimatePreviewRequest.class)).containsExactly(field);
    }

    @Test
    @DisplayName("수량은 소수 한 자리까지, 단가는 0원도 입력할 수 있다")
    void acceptsDecimalQuantityAndZeroPrice() {
        String item = """
                {"name": "청소", "quantity": 1.5, "unitPrice": 0, "vatType": "INCLUSIVE"}""";

        assertThat(invalidFields(previewWith(item), EstimatePreviewRequest.class)).isEmpty();
    }

    @Test
    @DisplayName("품목 목록은 비어 있거나 null을 포함할 수 없다")
    void rejectsEmptyOrNullItems() {
        assertThat(invalidFields(previewWith(""), EstimatePreviewRequest.class)).containsExactly("items");
        assertThat(invalidFields(previewWith("null"), EstimatePreviewRequest.class)).hasSize(1);
    }

    @Test
    @DisplayName("계약금을 직접 입력할 때만 계약금 금액이 필요하다")
    void requiresDepositAmountOnlyForCustomDeposit() {
        assertThat(invalidFields(deposit("CUSTOM", null))).containsExactly("depositAmount");
        assertThat(invalidFields(deposit("CUSTOM", -1L))).containsExactly("depositAmount");
        assertThat(invalidFields(deposit("CUSTOM", 0L))).isEmpty();
        assertThat(invalidFields(deposit("PERCENT_30", null))).isEmpty();

        String update = "{" + REQUIRED_ESTIMATE + """
                , "depositType": "CUSTOM", "estimateId": "401"}""";
        assertThat(invalidFields(update, UpdateEstimateRequest.class)).containsExactly("depositAmount");
        assertThat(invalidFields(CREATE.replace("NONE", "CUSTOM"), CreateDealRequest.class))
                .containsExactly("depositAmount");
    }

    @Test
    @DisplayName("고객과 공급자 정보를 보내면 안쪽 항목까지 검증한다")
    void validatesNestedCustomerAndSupplier() {
        String request = CREATE.replace("\"channel\"", """
                "customer": {"name": " "}, "supplier": {}, "channel\"""");

        assertThat(invalidFields(request, CreateDealRequest.class)).containsExactly(
                "customer.customerType", "customer.name",
                "supplier.accountHolder", "supplier.accountNumber", "supplier.address", "supplier.bank",
                "supplier.displayName", "supplier.phone",
                "supplier.representativeName");
    }

    @Test
    @DisplayName("선택 항목도 공백만 보내거나 저장 길이를 넘기면 거절한다")
    void rejectsBlankOrTooLongText() {
        String blank = CREATE.replace("\"channel\"", """
                "workAddress": " ", "customerNote": "\\n", "channel\"""");
        assertThat(invalidFields(blank, CreateDealRequest.class)).containsExactly("customerNote", "workAddress");

        String longest = CREATE.replace("에어컨 청소", "가".repeat(100));
        assertThat(invalidFields(longest, CreateDealRequest.class)).isEmpty();
        String tooLong = CREATE.replace("에어컨 청소", "가".repeat(101));
        assertThat(invalidFields(tooLong, CreateDealRequest.class)).containsExactly("title");
    }

    @Test
    @DisplayName("보낼 메시지는 비울 수 없고 200자까지 입력할 수 있다")
    void requiresMessageWithinLimit() {
        assertThat(invalidFields(new ResendEstimateRequest("401", SendChannel.SMS, " "))).containsExactly("message");
        assertThat(invalidFields(new ResendEstimateRequest("401", SendChannel.SMS, "가".repeat(200)))).isEmpty();
        assertThat(invalidFields(new ResendEstimateRequest("401", SendChannel.SMS, "가".repeat(201))))
                .containsExactly("message");
    }

    @Test
    @DisplayName("고객 전달 내용은 여러 줄로 입력할 수 있다")
    void acceptsMultilineCustomerNote() {
        String request = CREATE.replace("\"channel\"", """
                "customerNote": "첫 줄\\n둘째 줄", "channel\"""");

        assertThat(invalidFields(request, CreateDealRequest.class)).isEmpty();
    }

    private EstimatePreviewRequest deposit(String type, Long amount) {
        String json = "{" + REQUIRED_ESTIMATE + ", \"depositType\": \"" + type + "\", \"depositAmount\": " + amount + "}";
        return mapper.readValue(json, EstimatePreviewRequest.class);
    }

    private String previewWith(String items) {
        return """
                {"title": "에어컨 청소", "depositType": "NONE", "items": [%s]}""".formatted(items);
    }

    private List<String> invalidFields(String json, Class<?> type) {
        return invalidFields(mapper.readValue(json, type));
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
