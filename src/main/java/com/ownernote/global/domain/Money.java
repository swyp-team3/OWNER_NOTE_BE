package com.ownernote.global.domain;

/**
 * 원 단위 금액.
 */
public record Money(long amount) {

    public static final Money ZERO = new Money(0);

    public Money plus(Money other) {
        return new Money(Math.addExact(amount, other.amount));
    }

    public Money minus(Money other) {
        return new Money(Math.subtractExact(amount, other.amount));
    }
}
