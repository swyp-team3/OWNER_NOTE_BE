package com.ownernote.global.logging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestIdFilterTests {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    @DisplayName("클라이언트가 보낸 ID를 무시하고 새 UUID를 응답 헤더와 MDC에 동일하게 설정한다")
    void generatesServerRequestId() throws Exception {
        var request = new MockHttpServletRequest();
        String suppliedId = UUID.randomUUID().toString();
        request.addHeader("X-Request-ID", suppliedId);

        String requestId = performRequest(request);

        assertThat(requestId).isNotEqualTo(suppliedId);
        assertThat(UUID.fromString(requestId).version()).isEqualTo(4);
    }

    @Test
    @DisplayName("연속 요청마다 새 요청 ID를 생성하고 요청 종료 후 MDC에서 제거한다")
    void isolatesConsecutiveRequests() throws Exception {
        String first = performRequest(new MockHttpServletRequest());
        String second = performRequest(new MockHttpServletRequest());

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    @DisplayName("필터 체인에서 예외가 발생하면 요청 ID를 제거하고 예외를 그대로 전파한다")
    void clearsContextOnFailure() {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var failure = new IllegalStateException("test failure");

        assertThatThrownBy(() -> filter.doFilter(request, response, (req, res) -> {
            assertThat(MDC.get("requestId")).isNotBlank();
            MDC.put("memberId", "1001");
            throw failure;
        })).isSameAs(failure);

        assertThat(MDC.get("requestId")).isNull();
        assertThat(MDC.get("memberId")).isNull();
    }

    private String performRequest(MockHttpServletRequest request) throws Exception {
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(request, response, (req, res) -> {
            assertThat(MDC.get("requestId")).isNotBlank().isEqualTo(response.getHeader("X-Request-ID"));
            chain.doFilter(req, res);
        });

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(MDC.get("requestId")).isNull();
        return response.getHeader("X-Request-ID");
    }
}
