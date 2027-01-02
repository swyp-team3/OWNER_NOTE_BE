package com.ownernote.auth.mock;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;

/**
 * 로컬 H2에서 거래 화면을 개발할 때 모킹 인증을 사용한다.
 */
@Configuration
@Profile("local & !prod")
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
}
