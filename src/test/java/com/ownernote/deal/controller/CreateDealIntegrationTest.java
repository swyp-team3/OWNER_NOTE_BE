package com.ownernote.deal.controller;

import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.business.domain.BankCode;
import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.catalog.domain.CatalogItem;
import com.ownernote.catalog.repository.CatalogItemRepository;
import com.ownernote.customer.domain.Customer;
import com.ownernote.customer.domain.CustomerType;
import com.ownernote.customer.repository.CustomerRepository;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.DepositType;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.estimate.domain.EstimateSendHistory;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.domain.SendChannel;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.estimate.repository.EstimateSendHistoryRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import com.ownernote.support.BusinessFixture;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CreateDealIntegrationTest {

    private static final String PATH = "/api/v1/deals";
    private static final String MINIMAL_REQUEST = request("");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private Clock clock;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Autowired
    private DealRepository dealRepository;

    @Autowired
    private EstimateRepository estimateRepository;

    @Autowired
    private EstimateSendHistoryRepository estimateSendHistoryRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SessionTokenService sessionTokenService;

    private Long memberId;
    private Long otherMemberId;
    private String authorization;
    private String otherAuthorization;

    @BeforeEach
    void issueLoginTokens() {
        memberId = saveMember("create-deal-member");
        otherMemberId = saveMember("create-deal-other-member");
        authorization = "Bearer " + sessionTokenService.issue(memberId).accessToken();
        otherAuthorization = "Bearer " + sessionTokenService.issue(otherMemberId).accessToken();
    }

    @Test
    @DisplayName("Swagger의 요청 예시를 보내면 거래, 견적서, 발송 기록을 저장하고 공유 링크를 돌려준다")
    void createsDealFromDocumentedExample() throws Exception {
        saveBusiness(memberId);

        ResultActions result = send("send-1", documentedRequest("example"))
                .andExpect(status().isCreated())
                .andExpect(header().string(CACHE_CONTROL, "no-store"));

        Deal deal = onlyDeal();
        assertThat(deal.getName()).isEqualTo("에어컨 청소");
        assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_SENT);
        assertThat(deal.getScheduledDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(deal.getPaymentDueDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(deal.getShareToken()).hasSize(43);

        Estimate estimate = onlyEstimate();
        assertThat(estimate.getDealId()).isEqualTo(deal.getDealId());
        assertThat(estimate.getStatus()).isEqualTo(EstimateStatus.SENT);
        assertThat(estimate.getEstimateNumber()).isEqualTo(todayNumber("001"));
        assertThat(estimate.getCustomerName()).isEqualTo("김고객");
        assertThat(estimate.getCustomerPhone()).isEqualTo("010-0000-0001");
        assertThat(estimate.getCustomerType()).isEqualTo(CustomerType.INDIVIDUAL);
        assertThat(estimate.getScheduledDate()).isEqualTo(deal.getScheduledDate());
        assertThat(estimate.getPaymentDueDate()).isEqualTo(deal.getPaymentDueDate());
        assertThat(estimate.getSupplyAmount()).isEqualTo(new Money(160_000));
        assertThat(estimate.getVatAmount()).isEqualTo(Money.ZERO);
        assertThat(estimate.getTotalAmount()).isEqualTo(new Money(160_000));
        assertThat(estimate.getDepositType()).isEqualTo(DepositType.CUSTOM);
        assertThat(estimate.getDepositAmount()).isEqualTo(new Money(50_000));
        assertThat(estimate.getItems()).extracting(EstimateItem::getName, EstimateItem::getDisplayOrder)
                .containsExactly(tuple("에어컨 청소", 1));

        EstimateSendHistory sendHistory = onlySendHistory();
        assertThat(sendHistory.getEstimateId()).isEqualTo(estimate.getEstimateId());
        assertThat(sendHistory.getChannel()).isEqualTo(SendChannel.KAKAO);
        assertThat(sendHistory.getMessage()).isEqualTo("견적 확인 부탁드립니다.");

        result.andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.dealId").value(deal.getDealId().toString()))
                .andExpect(jsonPath("$.estimateId").value(estimate.getEstimateId().toString()))
                .andExpect(jsonPath("$.shareUrl").value("https://example.com/shared/" + deal.getShareToken()))
                .andExpect(jsonPath("$.sendRequestedAt").isNotEmpty());
    }

    @Test
    @DisplayName("보낸 거래는 전체 거래 목록에 보냄으로 나온다")
    void listsSentDeal() throws Exception {
        saveBusiness(memberId);
        send("send-1", MINIMAL_REQUEST).andExpect(status().isCreated());
        entityManager.flush();

        mockMvc.perform(get(PATH).header(AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].status").value("ESTIMATE_SENT"))
                .andExpect(jsonPath("$.items[0].totalAmount").value(88000));
    }

    @Test
    @DisplayName("공급자 정보를 생략하면 등록한 사업장 정보를 견적서에 남긴다")
    void copiesBusinessAsSupplier() throws Exception {
        saveBusiness(memberId);

        send("send-1", MINIMAL_REQUEST).andExpect(status().isCreated());

        Estimate estimate = onlyEstimate();
        assertThat(estimate.getSupplierName()).isEqualTo("맑은 청소");
        assertThat(estimate.getSupplierRepresentativeName()).isEqualTo("김사장");
        assertThat(estimate.getSupplierBusinessAddress()).isEqualTo("서울시 예시로 10");
        assertThat(estimate.getSupplierPhone()).isEqualTo("010-0000-0000");
        assertThat(estimate.getSupplierBusinessType()).isNull();
        assertThat(estimate.getSupplierBusinessCategory()).isNull();
        assertThat(estimate.getBank()).isEqualTo(BankCode.KB);
        assertThat(estimate.getAccountNumber()).isEqualTo("000-000-0000");
        assertThat(estimate.getAccountHolder()).isEqualTo("김사장");
    }

    @Test
    @DisplayName("공급자 정보를 보내면 이번 견적서에만 적용하고 사업장 정보는 그대로 둔다")
    void usesSupplierOnlyForThisEstimate() throws Exception {
        Business business = saveBusiness(memberId);

        send("send-1", documentedRequest("withoutCustomer")).andExpect(status().isCreated());

        Estimate estimate = onlyEstimate();
        assertThat(estimate.getSupplierName()).isEqualTo("맑은 청소 출장팀");
        assertThat(estimate.getSupplierBusinessType()).isEqualTo("서비스업");
        assertThat(estimate.getSupplierBusinessCategory()).isEqualTo("청소");
        assertThat(estimate.getCustomerName()).isNull();
        assertThat(estimate.getCustomerType()).isNull();
        entityManager.refresh(business);
        assertThat(business.getBusinessName()).isEqualTo("맑은 청소");
    }

    @Test
    @DisplayName("고객 전달 내용은 견적서에, 발송 메시지는 발송 기록에 따로 저장한다")
    void keepsCustomerNoteApartFromMessage() throws Exception {
        saveBusiness(memberId);

        send("send-1", request("\"customerNote\": \"주차비 별도\", \"workAddress\": \"서울시 작업로 1\","))
                .andExpect(status().isCreated());

        assertThat(onlyEstimate().getMessage()).isEqualTo("주차비 별도");
        assertThat(onlyEstimate().getWorkAddress()).isEqualTo("서울시 작업로 1");
        assertThat(onlySendHistory().getMessage()).isEqualTo("견적서 보내드려요");
    }

    @Test
    @DisplayName("같은 키로 다시 요청하면 거래를 새로 만들지 않고 처음 응답을 그대로 돌려준다")
    void returnsFirstResultForSameKey() throws Exception {
        saveBusiness(memberId);
        String firstResponse = send("send-1", MINIMAL_REQUEST)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        entityManager.flush();
        entityManager.clear();

        send("send-1", MINIMAL_REQUEST)
                .andExpect(status().isCreated())
                .andExpect(content().json(firstResponse, JsonCompareMode.STRICT));

        assertThat(dealRepository.count()).isEqualTo(1);
        assertThat(estimateSendHistoryRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("견적번호는 사업장마다 001부터 세고 사업장이 다르면 같은 키도 따로 처리한다")
    void numbersEstimatesPerBusiness() throws Exception {
        saveBusiness(memberId);
        saveBusiness(otherMemberId);

        send("send-1", MINIMAL_REQUEST).andExpect(status().isCreated());
        send("send-2", MINIMAL_REQUEST).andExpect(status().isCreated());
        send(otherAuthorization, "send-1", MINIMAL_REQUEST).andExpect(status().isCreated());

        assertThat(estimateRepository.findAll()).extracting(Estimate::getEstimateNumber)
                .containsExactly(todayNumber("001"), todayNumber("002"), todayNumber("001"));
        assertThat(dealRepository.findAll()).extracting(Deal::getShareToken).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("사업장 필수 정보가 비어 있으면 빠진 항목을 모두 알려주며 409로 응답하고 아무것도 저장하지 않는다")
    void rejectsIncompleteBusiness() throws Exception {
        Business business = saveBusiness(memberId);
        ReflectionTestUtils.setField(business, "accountNumber", null);
        ReflectionTestUtils.setField(business, "businessAddress", " ");

        send("send-1", MINIMAL_REQUEST)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("BUSINESS_REQUIRED"))
                .andExpect(jsonPath("$.error.details[*].field")
                        .value(containsInAnyOrder("supplier.accountNumber", "supplier.address")))
                .andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));

        assertThat(dealRepository.count()).isZero();
    }

    @Test
    @DisplayName("사업장을 등록하지 않은 회원은 409 BUSINESS_REQUIRED를 받는다")
    void rejectsMemberWithoutBusiness() throws Exception {
        send("send-1", MINIMAL_REQUEST)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("BUSINESS_REQUIRED"));
    }

    @Test
    @DisplayName("내 사업장에 저장된 고객과 등록 품목은 거래와 견적 품목에 연결한다")
    void linksOwnCustomerAndCatalogItem() throws Exception {
        Long businessId = saveBusiness(memberId).getBusinessId();
        Long customerId = saveCustomer(businessId);
        Long catalogItemId = saveCatalogItem(businessId);

        send("send-1", requestWithReferences(customerId.toString(), catalogItemId.toString()))
                .andExpect(status().isCreated());

        assertThat(onlyDeal().getCustomerId()).isEqualTo(customerId);
        assertThat(onlyEstimate().getItems().getFirst().getCatalogItemId()).isEqualTo(catalogItemId);
    }

    @Test
    @DisplayName("다른 사업장의 고객이나 등록 품목, 숫자가 아닌 ID는 해당 필드를 알려주며 400으로 응답한다")
    void rejectsReferencesOfOtherBusiness() throws Exception {
        Long businessId = saveBusiness(memberId).getBusinessId();
        Long otherBusinessId = saveBusiness(otherMemberId).getBusinessId();
        String customerId = saveCustomer(businessId).toString();

        expectInvalid(send("send-1", requestWithReferences(saveCustomer(otherBusinessId).toString(), "1")),
                "customer.customerId", "INVALID_VALUE");
        expectInvalid(send("send-1", requestWithReferences("abc", "1")), "customer.customerId", "INVALID_VALUE");
        expectInvalid(send("send-1", requestWithReferences(customerId, saveCatalogItem(otherBusinessId).toString())),
                "items[0].catalogItemId", "INVALID_VALUE");
        assertThat(dealRepository.count()).isZero();
    }

    @Test
    @DisplayName("은행 목록에 없는 은행명을 보내면 은행 필드를 알려주며 400으로 응답한다")
    void rejectsUnknownBank() throws Exception {
        saveBusiness(memberId);

        expectInvalid(send("send-1", documentedRequest("withoutCustomer").replace("KB국민은행", "없는은행")),
                "supplier.bank", "INVALID_VALUE");
    }

    @Test
    @DisplayName("직접 입력한 계약금이 합계를 넘으면 422로 응답하고 아무것도 저장하지 않는다")
    void rejectsDepositOverTotal() throws Exception {
        saveBusiness(memberId);

        send("send-1", MINIMAL_REQUEST.replace("\"depositType\": \"NONE\"",
                "\"depositType\": \"CUSTOM\", \"depositAmount\": 88001"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("DEPOSIT_EXCEEDS_TOTAL"));

        assertThat(dealRepository.count()).isZero();
    }

    @Test
    @DisplayName("중복 요청 방지 키가 없으면 400으로 응답한다")
    void rejectsMissingKey() throws Exception {
        expectInvalid(mockMvc.perform(post(PATH).header(AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON).content(MINIMAL_REQUEST)), "Idempotency-Key", "REQUIRED");
    }

    @ParameterizedTest(name = "{0}자")
    @CsvSource({"200, 201", "201, 400"})
    @DisplayName("발송 메시지는 200자까지 보낼 수 있다")
    void limitsMessageLength(int length, int expectedStatus) throws Exception {
        saveBusiness(memberId);

        send("send-1", MINIMAL_REQUEST.replace("견적서 보내드려요", "가".repeat(length)))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(post(PATH).header("Idempotency-Key", "send-1")
                        .contentType(MediaType.APPLICATION_JSON).content(MINIMAL_REQUEST))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    private ResultActions send(String idempotencyKey, String body) throws Exception {
        return send(authorization, idempotencyKey, body);
    }

    private ResultActions send(String token, String idempotencyKey, String body) throws Exception {
        return mockMvc.perform(post(PATH)
                .header(AUTHORIZATION, token)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void expectInvalid(ResultActions result, String field, String code) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details.length()").value(1))
                .andExpect(jsonPath("$.error.details[0].field").value(field))
                .andExpect(jsonPath("$.error.details[0].code").value(code));
    }

    private static String request(String extraFields) {
        return """
                {
                  "title": "에어컨 청소", %s
                  "items": [{"name": "에어컨 청소", "quantity": 1, "unitPrice": 80000, "vatType": "EXCLUSIVE"}],
                  "depositType": "NONE", "channel": "SMS", "message": "견적서 보내드려요"
                }
                """.formatted(extraFields);
    }

    private String requestWithReferences(String customerId, String catalogItemId) {
        return request("\"customer\": {\"customerType\": \"INDIVIDUAL\", \"customerId\": \"%s\"},".formatted(customerId))
                .replace("\"quantity\": 1,", "\"quantity\": 1, \"catalogItemId\": \"%s\",".formatted(catalogItemId));
    }

    private String documentedRequest(String name) throws Exception {
        try (InputStream spec = getClass().getResourceAsStream("/static/openapi/ownernote-v1.json")) {
            JsonNode examples = jsonMapper.readTree(spec)
                    .at("/paths/~1api~1v1~1deals/post/requestBody/content/application~1json/examples");
            return examples.path(name).path("value").toString();
        }
    }

    private String todayNumber(String sequence) {
        return "Q-" + LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + sequence;
    }

    private Long saveMember(String providerUserId) {
        return memberRepository.save(Member.create(OAuthProvider.KAKAO, providerUserId, null, null)).getMemberId();
    }

    private Business saveBusiness(Long memberId) {
        return businessRepository.save(BusinessFixture.business(memberId));
    }

    private Long saveCustomer(Long businessId) {
        return customerRepository.save(Customer.builder().businessId(businessId).name("김고객").build()).getCustomerId();
    }

    private Long saveCatalogItem(Long businessId) {
        return catalogItemRepository.save(CatalogItem.create(businessId, "에어컨 청소", new Money(80_000), "대"))
                .getCatalogItemId();
    }

    private Deal onlyDeal() {
        return only(dealRepository.findAll());
    }

    private Estimate onlyEstimate() {
        return only(estimateRepository.findAll());
    }

    private EstimateSendHistory onlySendHistory() {
        return only(estimateSendHistoryRepository.findAll());
    }

    private static <T> T only(List<T> values) {
        assertThat(values).hasSize(1);
        return values.getFirst();
    }
}
