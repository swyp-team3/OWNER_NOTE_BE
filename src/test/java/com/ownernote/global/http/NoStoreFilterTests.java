package com.ownernote.global.http;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class NoStoreFilterTests {

    private final NoStoreFilter filter = new NoStoreFilter();

    @Test
    @DisplayName("/api/ 경로의 응답에 Cache-Control: no-store를 설정한다")
    void setsNoStoreOnApiResponse() throws Exception {
        var response = performRequest("/api/v1/deals");

        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    @DisplayName("/api/ 밖의 경로에는 Cache-Control을 설정하지 않는다")
    void doesNotSetNoStoreOutsideApi() throws Exception {
        var response = performRequest("/openapi/ownernote-v1.json");

        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isNull();
    }

    @Test
    @DisplayName("요청을 처리하기 전에 헤더를 설정해 이후 응답을 쓰는 코드가 덮어쓸 수 있다")
    void setsHeaderBeforeChain() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/deals");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) ->
                assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store"));
    }

    private MockHttpServletResponse performRequest(String path) throws Exception {
        var request = new MockHttpServletRequest("GET", path);
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> {
        });
        return response;
    }
}
