package com.ownernote.global.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * 원 단위 금액.
 */
public record Money(long amount) {

    public static final Money ZERO = new Money(0);

    public static Money sum(Collection<Money> amounts) {
        return amounts.stream().reduce(ZERO, Money::plus);
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(amount, other.amount));
    }

    public Money minus(Money other) {
        return new Money(Math.subtractExact(amount, other.amount));
    }

    public Money min(Money other) {
        return amount <= other.amount ? this : other;
    }

    public Money max(Money other) {
        return amount >= other.amount ? this : other;
    }

    /** 1원 미만은 반올림한다. */
    public Money multiply(BigDecimal multiplier) {
        return new Money(BigDecimal.valueOf(amount).multiply(multiplier)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact());
    }

    /** 1원 미만은 반올림한다. */
    public Money divide(BigDecimal divisor) {
        return new Money(BigDecimal.valueOf(amount).divide(divisor, 0, RoundingMode.HALF_UP).longValueExact());
    }

    public boolean isPositive() {
        return amount > 0;
    }

    public boolean isNegative() {
        return amount < 0;
    }

    public boolean isGreaterThan(Money other) {
        return amount > other.amount;
    }
}
