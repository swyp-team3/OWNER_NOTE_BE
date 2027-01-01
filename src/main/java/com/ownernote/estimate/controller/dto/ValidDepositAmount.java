package com.ownernote.estimate.controller.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 계약금을 직접 입력(CUSTOM)하면 depositAmount가 있어야 한다.
 */
@Documented
@Constraint(validatedBy = DepositAmountValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@interface ValidDepositAmount {

    String message() default "계약금을 직접 입력할 때는 금액이 필요합니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
