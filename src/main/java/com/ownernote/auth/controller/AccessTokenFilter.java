package com.ownernote.auth.controller;

import com.ownernote.auth.service.AuthError;
import com.ownernote.auth.service.AuthException;
import com.ownernote.auth.service.SessionTokenService;
import com.ownernote.common.controller.GlobalExceptionHandler;
import com.ownernote.common.controller.dto.ErrorResponse;
import com.ownernote.deal.service.DealAccessService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.RequestPath;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.util.NumberUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Profile("!local | !local-mock | prod")
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
@RequiredArgsConstructor
public class AccessTokenFilter extends OncePerRequestFilter {

    public static final String MEMBER_ID = "memberId";
    private static final Pattern BEARER = Pattern.compile("(?i)Bearer +([A-Za-z0-9_-]{43})");
    private static final PathPatternParser PATHS = PathPatternParser.defaultInstance;
    private static final PathPattern API = PATHS.parse("/api/v1/**");
    private static final PathPattern DEAL = PATHS.parse("/api/v1/deals/{dealId}/**");
    private static final PathPattern DEAL_LISTS = PATHS.parse(
            "/api/v1/deals/{list:summary|estimate-confirmed|work-in-progress|work-completed-unpaid}");
    private static final PathPattern SHARED_DOCUMENT = PATHS.parse("/api/v1/shared/{shareToken}");
    private static final List<PathPattern> PUBLIC_POST = List.of(
            PATHS.parse("/api/v1/auth/social/kakao"),
            PATHS.parse("/api/v1/auth/social/apple/challenges"),
            PATHS.parse("/api/v1/auth/social/apple"),
            PATHS.parse("/api/v1/auth/refresh"),
            PATHS.parse("/api/v1/auth/logout"),
            PATHS.parse("/api/v1/shared/{shareToken}/views"),
            PATHS.parse("/api/v1/shared/{shareToken}/accept")
    );

    private final SessionTokenService tokens;
    private final DealAccessService deals;
    private final GlobalExceptionHandler errors;
    private final JsonMapper mapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        PathContainer path = RequestPath.parse(request.getRequestURI(), request.getContextPath()).pathWithinApplication();
        if (API.matches(path) && !isPublic(request.getMethod(), path)) {
            try {
                Long memberId = tokens.authenticate(readToken(request));
                request.setAttribute(MEMBER_ID, memberId);
                MDC.put(MEMBER_ID, memberId.toString());
                checkDealAccess(path, memberId);
            } catch (AuthException exception) {
                writeError(response, errors.handleBusiness(exception));
                return;
            } catch (TransientDataAccessException | CannotCreateTransactionException exception) {
                writeError(response, errors.handleUnavailable(exception));
                return;
            } catch (RuntimeException exception) {
                writeError(response, errors.handleInternalError(exception));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isPublic(String method, PathContainer path) {
        if (HttpMethod.GET.matches(method)) {
            return SHARED_DOCUMENT.matches(path);
        }
        return HttpMethod.POST.matches(method) && PUBLIC_POST.stream().anyMatch(pattern -> pattern.matches(path));
    }

    private String readToken(HttpServletRequest request) {
        var headers = request.getHeaders(HttpHeaders.AUTHORIZATION);
        if (!headers.hasMoreElements()) {
            throw new AuthException(AuthError.UNAUTHENTICATED);
        }
        Matcher bearer = BEARER.matcher(headers.nextElement());
        if (headers.hasMoreElements() || !bearer.matches()) {
            throw new AuthException(AuthError.UNAUTHENTICATED);
        }
        return bearer.group(1);
    }

    private void checkDealAccess(PathContainer path, Long memberId) {
        PathPattern.PathMatchInfo match = DEAL.matchAndExtract(path);
        if (match == null || DEAL_LISTS.matches(path)) {
            return;
        }
        Long dealId;
        try {
            dealId = NumberUtils.parseNumber(match.getUriVariables().get("dealId"), Long.class);
        } catch (IllegalArgumentException exception) {
            // 잘못된 경로 변수는 MVC에서 다른 입력과 같은 검증 오류로 처리한다.
            return;
        }
        deals.requireOwnedDeal(memberId, dealId);
    }

    private void writeError(HttpServletResponse response, ResponseEntity<ErrorResponse> error) throws IOException {
        response.setStatus(error.getStatusCode().value());
        error.getHeaders().forEach((name, values) -> values.forEach(value -> response.addHeader(name, value)));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), error.getBody());
    }
}
