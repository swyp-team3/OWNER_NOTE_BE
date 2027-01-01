package com.ownernote.auth.mock;

import com.ownernote.common.controller.dto.ErrorDetail;
import com.ownernote.common.controller.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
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

    static final String MEMBER_ID_ATTRIBUTE = MockAuthInterceptor.class.getName() + ".memberId";

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String MOCK_TOKEN_PREFIX = "mock-";
    private static final String REQUEST_ID_MDC_KEY = "requestId";
    private static final String UNAUTHENTICATED_CODE = "UNAUTHENTICATED";
    private static final String UNAUTHENTICATED_MESSAGE = "다시 로그인해 주세요.";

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

        request.setAttribute(MEMBER_ID_ATTRIBUTE, memberId);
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
                UNAUTHENTICATED_CODE,
                UNAUTHENTICATED_MESSAGE,
                MDC.get(REQUEST_ID_MDC_KEY),
                false,
                List.of());

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(jsonMapper.writeValueAsString(new ErrorResponse(detail)));
    }
}
