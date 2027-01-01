package com.ownernote.auth.mock;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 카카오·애플 로그인이 머지되기 전까지 쓰는 모킹 인증을 등록한다.
 * {@code ownernote.auth.mock.enabled=true}일 때만 켜지며, 이 값은 application-local.yml에만 둔다.
 * 로그인이 구현되면 auth/mock 패키지와 이 속성을 함께 지운다.
 */
@Configuration
@ConditionalOnProperty(prefix = "ownernote.auth.mock", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class MockAuthWebConfig implements WebMvcConfigurer {

    private final JsonMapper jsonMapper;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new MockAuthInterceptor(jsonMapper))
                .addPathPatterns("/api/v1/**")
                .excludePathPatterns("/api/v1/auth/**", "/api/v1/shared/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new LoginMemberArgumentResolver());
    }
}
