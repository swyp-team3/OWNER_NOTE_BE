package com.ownernote.global.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
