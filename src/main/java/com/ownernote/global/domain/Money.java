package com.ownernote.global.domain;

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

    public boolean isPositive() {
        return amount > 0;
    }
}
