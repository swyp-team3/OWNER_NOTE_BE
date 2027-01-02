package com.ownernote.global.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class VatTypeTest {

    @ParameterizedTest
    @CsvSource({
            "EXCLUSIVE, 100000, 100000, 10000",
            "EXCLUSIVE, 5, 5, 1",
            "EXCLUSIVE, 4, 4, 0",
            "EXCLUSIVE, 0, 0, 0",
            "INCLUSIVE, 110000, 100000, 10000",
            "INCLUSIVE, 50000, 45455, 4545",
            "INCLUSIVE, 6, 5, 1",
            "INCLUSIVE, 1, 1, 0",
            "INCLUSIVE, 0, 0, 0",
            "NOT_APPLICABLE, 50000, 50000, 0",
            "NOT_APPLICABLE, 1, 1, 0"
    })
    @DisplayName("부가세 유형에 따라 품목 금액에서 공급가액과 세액을 구하고 1원 미만은 반올림한다")
    void calculatesSupplyAndVatByType(VatType vatType, long lineAmount, long expectedSupply, long expectedVat) {
        Money money = new Money(lineAmount);

        assertThat(vatType.supplyAmountOf(money)).isEqualTo(new Money(expectedSupply));
        assertThat(vatType.vatAmountOf(money)).isEqualTo(new Money(expectedVat));
    }
}
