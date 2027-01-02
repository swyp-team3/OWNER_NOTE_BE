package com.ownernote.auth.controller;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * {@link LoginMember}가 붙은 인자에 인증 과정에서 요청에 담은 회원 ID를 넣는다.
 */
public class LoginMemberArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(LoginMember.class)
                && Long.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Object memberId = webRequest.getAttribute(
                AccessTokenFilter.MEMBER_ID, RequestAttributes.SCOPE_REQUEST);
        if (memberId instanceof Long id) {
            return id;
        }
        throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
    }
}
