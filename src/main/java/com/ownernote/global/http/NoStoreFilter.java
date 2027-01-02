package com.ownernote.global.http;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 인증이 필요한 API 응답을 캐시에 저장하지 않도록 {@code Cache-Control: no-store}를 설정한다.
 * 정상 응답과 에러 응답 모두 여기서 한 번에 처리하므로 컨트롤러와 예외 처리기는 헤더를 직접 만들지 않는다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class NoStoreFilter extends OncePerRequestFilter {

    private static final String API_PATH_PREFIX = "/api/";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(API_PATH_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        filterChain.doFilter(request, response);
    }
}
