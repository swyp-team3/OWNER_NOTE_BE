package com.ownernote.estimate.controller.dto;

/**
 * 계약금 방식과 직접 입력 금액을 함께 받는 요청.
 */
interface DepositTerms {

    /** 앱(JavaScript)에서 정확히 표현할 수 있는 최대 정수. */
    long MAX_AMOUNT = 9_007_199_254_740_991L;

    DepositType depositType();

    Long depositAmount();
}
