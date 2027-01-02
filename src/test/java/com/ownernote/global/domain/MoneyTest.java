package com.ownernote.global.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @Test
    @DisplayName("금액을 더하고 뺀다")
    void addsAndSubtractsAmounts() {
        Money total = new Money(100_000);
        Money deposit = new Money(30_000);

        assertThat(total.plus(deposit)).isEqualTo(new Money(130_000));
        assertThat(total.minus(deposit)).isEqualTo(new Money(70_000));
    }

    @Test
    @DisplayName("여러 금액을 모두 더하고 비어 있으면 0원이다")
    void sumsAmounts() {
        assertThat(Money.sum(List.of(new Money(100_000), new Money(50_000)))).isEqualTo(new Money(150_000));
        assertThat(Money.sum(List.of())).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("두 금액 중 작은 값과 큰 값을 고른다")
    void picksMinAndMax() {
        Money small = new Money(10_000);
        Money large = new Money(30_000);

        assertThat(small.min(large)).isEqualTo(small);
        assertThat(large.min(small)).isEqualTo(small);
        assertThat(small.max(large)).isEqualTo(large);
        assertThat(new Money(-5).max(Money.ZERO)).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("0원 초과일 때만 양수다")
    void isPositiveOnlyOverZero() {
        assertThat(new Money(1).isPositive()).isTrue();
        assertThat(Money.ZERO.isPositive()).isFalse();
        assertThat(new Money(-1).isPositive()).isFalse();
    }

    @Test
    @DisplayName("곱하고 나눌 때 1원 미만은 반올림한다")
    void roundsToNearestWon() {
        assertThat(new Money(5).multiply(new BigDecimal("0.1"))).isEqualTo(new Money(1));
        assertThat(new Money(4).multiply(new BigDecimal("0.1"))).isEqualTo(Money.ZERO);
        assertThat(new Money(100_000).divide(new BigDecimal("1.1"))).isEqualTo(new Money(90_909));
    }

    @Test
    @DisplayName("다른 금액보다 클 때만 크다고 판단한다")
    void comparesAmounts() {
        assertThat(new Money(2).isGreaterThan(new Money(1))).isTrue();
        assertThat(new Money(1).isGreaterThan(new Money(1))).isFalse();
    }

    @Test
    @DisplayName("0원 미만일 때만 음수다")
    void isNegativeOnlyUnderZero() {
        assertThat(new Money(-1).isNegative()).isTrue();
        assertThat(Money.ZERO.isNegative()).isFalse();
        assertThat(new Money(1).isNegative()).isFalse();
    }
}
