package com.ownernote.auth.mock;

import com.ownernote.auth.controller.AccessTokenFilter;
import com.ownernote.common.controller.dto.ErrorDetail;
import com.ownernote.common.controller.dto.ErrorResponse;
import com.ownernote.common.exception.CommonErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * {@code Authorization: Bearer mock-{memberId}} 토큰에서 회원 ID를 꺼내 요청에 담는다.
 * 토큰이 없거나 형식이 틀리면 401 UNAUTHENTICATED를 반환한다.
 */
@RequiredArgsConstructor
public class MockAuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String MOCK_TOKEN_PREFIX = "mock-";
    private static final String REQUEST_ID_MDC_KEY = "requestId";

    private final JsonMapper jsonMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        Long memberId = parseMemberId(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (memberId == null) {
            writeUnauthenticated(response);
            return false;
        }

        request.setAttribute(AccessTokenFilter.MEMBER_ID, memberId);
        MDC.put(AccessTokenFilter.MEMBER_ID, memberId.toString());
        return true;
    }

    private Long parseMemberId(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return null;
        }

        String token = authorization.substring(BEARER_PREFIX.length()).trim();
        if (!token.startsWith(MOCK_TOKEN_PREFIX)) {
            return null;
        }

        try {
            long memberId = Long.parseLong(token.substring(MOCK_TOKEN_PREFIX.length()));
            return memberId > 0 ? memberId : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void writeUnauthenticated(HttpServletResponse response) throws IOException {
        ErrorDetail detail = new ErrorDetail(
                CommonErrorCode.UNAUTHENTICATED.code(),
                CommonErrorCode.UNAUTHENTICATED.message(),
                MDC.get(REQUEST_ID_MDC_KEY),
                CommonErrorCode.UNAUTHENTICATED.retryable(),
                List.of());

        response.setStatus(CommonErrorCode.UNAUTHENTICATED.status().value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(jsonMapper.writeValueAsString(new ErrorResponse(detail)));
    }
}
