package com.ownernote.auth.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.profiles.active=local,local-mock",
        "spring.datasource.url=jdbc:h2:mem:local-mock-authentication"
})
class LocalMockAuthenticationTests {

    private static final String SUMMARY = "/api/v1/deals/summary";

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("로컬에서 임시 인증을 명시적으로 켜면 임시 토큰으로 조회할 수 있다")
    void acceptsMockTokenWhenEnabledLocally() throws Exception {
        mvc.perform(get(SUMMARY).header(HttpHeaders.AUTHORIZATION, "Bearer mock-1"))
                .andExpect(status().isOk());
        mvc.perform(get(SUMMARY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }
}
