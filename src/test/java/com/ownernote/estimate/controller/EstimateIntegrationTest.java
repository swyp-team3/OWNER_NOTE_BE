package com.ownernote.estimate.controller;

import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import com.ownernote.member.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest
@Transactional
class EstimateIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private MemberRepository members;

    @Autowired
    private SessionTokenService sessions;

    private String authorization;

    @BeforeEach
    void issueAccessToken() {
        Member member = members.save(Member.create(OAuthProvider.KAKAO, "estimate-preview", null, null));
        authorization = "Bearer " + sessions.issue(member.getMemberId()).accessToken();
    }

    @Test
    @DisplayName("Swagger의 요청 예시를 보내면 Swagger의 성공 예시와 같은 응답을 준다")
    void matchesDocumentedExample() throws Exception {
        JsonNode operation = previewOperation();
        String request = operation.at("/requestBody/content/application~1json/examples/example/value").toString();
        String response = operation.at("/responses/200/content/application~1json/examples/example/value").toString();

        preview(request)
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Request-ID"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json(response, JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("품목마다 다른 부가세를 적용하고 순서를 1부터 매기며 생략한 단위는 응답에서도 뺀다")
    void previewsMultipleItems() throws Exception {
        preview("""
                {
                  "title": "에어컨 청소",
                  "items": [
                    {"name": "벽걸이", "quantity": 1.5, "unitPrice": 10001, "vatType": "EXCLUSIVE"},
                    {"name": "스탠드", "quantity": 1, "unit": "대", "unitPrice": 55000, "vatType": "INCLUSIVE"},
                    {"name": "출장비", "quantity": 1, "unitPrice": 10000, "vatType": "NOT_APPLICABLE"}
                  ],
                  "depositType": "FULL"
                }
                """)
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "supplyAmount": 75002,
                          "vatAmount": 6500,
                          "totalAmount": 81502,
                          "depositAmount": 81502,
                          "items": [
                            {"name": "벽걸이", "quantity": 1.5, "unitPrice": 10001, "vatType": "EXCLUSIVE",
                             "displayOrder": 1, "lineAmount": 15002},
                            {"name": "스탠드", "quantity": 1, "unit": "대", "unitPrice": 55000, "vatType": "INCLUSIVE",
                             "displayOrder": 2, "lineAmount": 55000},
                            {"name": "출장비", "quantity": 1, "unitPrice": 10000, "vatType": "NOT_APPLICABLE",
                             "displayOrder": 3, "lineAmount": 10000}
                          ]
                        }
                        """, JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("계약금이 합계를 넘으면 계약금 필드를 알려주며 422로 응답한다")
    void rejectsDepositOverTotal() throws Exception {
        preview(request("80000", "CUSTOM", "80001"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("DEPOSIT_EXCEEDS_TOTAL"))
                .andExpect(jsonPath("$.error.message").value("계약금은 견적 합계를 넘을 수 없어요."))
                .andExpect(jsonPath("$.error.details[0].field").value("depositAmount"))
                .andExpect(jsonPath("$.error.details[0].code").value("INVALID_VALUE"));
    }

    @Test
    @DisplayName("합계가 최대 금액을 넘으면 422로 응답한다")
    void rejectsTotalOverLimit() throws Exception {
        String request = """
                {"title": "청소", "depositType": "NONE",
                 "items": [{"name": "청소", "quantity": 2, "unitPrice": 9007199254740991, "vatType": "NOT_APPLICABLE"}]}
                """;

        preview(request)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("INVALID_ESTIMATE"))
                .andExpect(jsonPath("$.error.details").isEmpty());
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401 UNAUTHENTICATED를 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(post("/api/v1/estimates/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("80000", "NONE", "null")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("품목의 부가세 유형이 빠지면 해당 품목을 알려주며 400으로 응답한다")
    void rejectsItemWithoutVatType() throws Exception {
        preview("""
                {"title": "청소", "depositType": "NONE", "items": [{"name": "청소", "quantity": 1, "unitPrice": 80000}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details[0].field").value("items[0].vatType"))
                .andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));
    }

    @Test
    @DisplayName("계약금을 직접 입력으로 고르고 금액을 보내지 않으면 계약금 필드를 알려주며 400으로 응답한다")
    void rejectsCustomDepositWithoutAmount() throws Exception {
        preview("""
                {"title": "청소", "depositType": "CUSTOM",
                 "items": [{"name": "청소", "quantity": 1, "unitPrice": 80000, "vatType": "NOT_APPLICABLE"}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.error.details.length()").value(1))
                .andExpect(jsonPath("$.error.details[0].field").value("depositAmount"))
                .andExpect(jsonPath("$.error.details[0].code").value("REQUIRED"));
    }

    private ResultActions preview(String body) throws Exception {
        return mockMvc.perform(post("/api/v1/estimates/preview")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String request(String unitPrice, String depositType, String depositAmount) {
        return """
                {"title": "청소", "depositType": "%s", "depositAmount": %s,
                 "items": [{"name": "청소", "quantity": 1, "unitPrice": %s, "vatType": "NOT_APPLICABLE"}]}
                """.formatted(depositType, depositAmount, unitPrice);
    }

    private JsonNode previewOperation() throws IOException {
        try (InputStream spec = getClass().getResourceAsStream("/static/openapi/ownernote-v1.json")) {
            return jsonMapper.readTree(spec).at("/paths/~1api~1v1~1estimates~1preview/post");
        }
    }
}
