package com.ownernote.global.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

@Getter
@RequiredArgsConstructor
public enum VatType {
    EXCLUSIVE("부가세 별도"),
    INCLUSIVE("부가세 포함"),
    NOT_APPLICABLE("부가세 해당 없음");

    private static final BigDecimal VAT_RATE = new BigDecimal("0.1");
    private static final BigDecimal VAT_INCLUDED_RATE = new BigDecimal("1.1");

    private final String displayName;

    /**
     * 품목 금액에서 공급가액을 구한다. 부가세 포함이면 1.1로 나누고, 그 외에는 품목 금액이 공급가액이다.
     * 1원 미만은 반올림한다.
     */
    public Money supplyAmountOf(Money lineAmount) {
        return this == INCLUSIVE ? lineAmount.divide(VAT_INCLUDED_RATE) : lineAmount;
    }

    /**
     * 품목 금액에서 세액을 구한다. 부가세 별도는 공급가액의 10%, 포함은 품목 금액에서 공급가액을 뺀 값, 해당 없음은 0원이다.
     * 1원 미만은 반올림한다.
     */
    public Money vatAmountOf(Money lineAmount) {
        Money supplyAmount = supplyAmountOf(lineAmount);
        return switch (this) {
            case EXCLUSIVE -> supplyAmount.multiply(VAT_RATE);
            case INCLUSIVE -> lineAmount.minus(supplyAmount);
            case NOT_APPLICABLE -> Money.ZERO;
        };
    }
}
