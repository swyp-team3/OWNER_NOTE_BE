package com.ownernote.auth.mock;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 로그인한 회원의 ID를 컨트롤러 인자로 받는다. 카카오·애플 로그인이 머지되기 전까지 쓰는 임시 어노테이션이다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginMember {
}
