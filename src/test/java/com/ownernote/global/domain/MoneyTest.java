package com.ownernote.global.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
    @DisplayName("0원 초과일 때만 양수다")
    void isPositiveOnlyOverZero() {
        assertThat(new Money(1).isPositive()).isTrue();
        assertThat(Money.ZERO.isPositive()).isFalse();
        assertThat(new Money(-1).isPositive()).isFalse();
    }
}
