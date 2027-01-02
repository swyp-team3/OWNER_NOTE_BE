package com.ownernote.invoice.domain;

import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceAdjustmentTest {

    @Test
    @DisplayName("입력한 값을 그대로 보관한다")
    void keepsGivenValues() {
        InvoiceAdjustment adjustment = InvoiceAdjustment.create(
                AdjustmentType.ADDITION, "전원 배선 교체", "현장 확인 후 추가",
                BigDecimal.ONE, "식", new Money(50_000), VatType.EXCLUSIVE);

        assertThat(adjustment.getAdjustmentType()).isEqualTo(AdjustmentType.ADDITION);
        assertThat(adjustment.getUnit()).isEqualTo("식");
        assertThat(adjustment.getTitle()).isEqualTo("전원 배선 교체");
        assertThat(adjustment.getReason()).isEqualTo("현장 확인 후 추가");
        assertThat(adjustment.getQuantity()).isEqualByComparingTo("1");
        assertThat(adjustment.getUnitPrice()).isEqualTo(new Money(50_000));
    }

    @Test
    @DisplayName("부가세 별도 항목은 수량과 단가를 곱한 금액이 공급가액이고 그 10%가 세액이라 조정 금액은 세액을 더한 금액이다")
    void addsVatOnTopWhenExclusive() {
        InvoiceAdjustment adjustment = addition(BigDecimal.ONE, 50_000, VatType.EXCLUSIVE);

        assertThat(adjustment.getVatType()).isEqualTo(VatType.EXCLUSIVE);
        assertThat(adjustment.getSupplyAmount()).isEqualTo(new Money(50_000));
        assertThat(adjustment.getVatAmount()).isEqualTo(new Money(5_000));
        assertThat(adjustment.getAmount()).isEqualTo(new Money(55_000));
    }

    @Test
    @DisplayName("부가세 포함 항목은 금액을 1.1로 나눠 공급가액을 구하고 나머지를 세액으로 하며 조정 금액은 입력 금액과 같다")
    void splitsAmountWhenInclusive() {
        InvoiceAdjustment adjustment = addition(BigDecimal.ONE, 50_000, VatType.INCLUSIVE);

        assertThat(adjustment.getVatType()).isEqualTo(VatType.INCLUSIVE);
        assertThat(adjustment.getSupplyAmount()).isEqualTo(new Money(45_455));
        assertThat(adjustment.getVatAmount()).isEqualTo(new Money(4_545));
        assertThat(adjustment.getAmount()).isEqualTo(new Money(50_000));
    }

    @Test
    @DisplayName("부가세 해당 없음 항목은 금액 전체가 공급가액이고 세액은 0원이다")
    void hasNoVatWhenNotApplicable() {
        InvoiceAdjustment adjustment = addition(BigDecimal.ONE, 50_000, VatType.NOT_APPLICABLE);

        assertThat(adjustment.getVatType()).isEqualTo(VatType.NOT_APPLICABLE);
        assertThat(adjustment.getSupplyAmount()).isEqualTo(new Money(50_000));
        assertThat(adjustment.getVatAmount()).isEqualTo(Money.ZERO);
        assertThat(adjustment.getAmount()).isEqualTo(new Money(50_000));
    }

    @Test
    @DisplayName("부가세 별도 항목의 세액은 수량을 곱한 공급가액에서 구해 1원 미만을 반올림한다")
    void calculatesVatFromQuantityTimesUnitPriceWhenExclusive() {
        InvoiceAdjustment adjustment = addition(new BigDecimal("2.5"), 333, VatType.EXCLUSIVE);

        assertThat(adjustment.getSupplyAmount()).isEqualTo(new Money(833));
        assertThat(adjustment.getVatAmount()).isEqualTo(new Money(83));
        assertThat(adjustment.getAmount()).isEqualTo(new Money(916));
    }

    @Test
    @DisplayName("조정 금액은 수량과 단가를 곱해 원 단위로 반올림한다")
    void roundsQuantityTimesUnitPriceToWon() {
        assertThat(addition(new BigDecimal("1.5"), 333, VatType.NOT_APPLICABLE).getAmount()).isEqualTo(new Money(500));
        assertThat(addition(new BigDecimal("0.1"), 5, VatType.NOT_APPLICABLE).getAmount()).isEqualTo(new Money(1));
        assertThat(addition(new BigDecimal("2.5"), 10_000, VatType.NOT_APPLICABLE).getAmount()).isEqualTo(new Money(25_000));
    }

    @Test
    @DisplayName("차감 항목도 금액은 양수로 보관하고 공급가액과 세액도 같은 방식으로 나눈다")
    void keepsDeductionAmountPositive() {
        InvoiceAdjustment adjustment = InvoiceAdjustment.create(
                AdjustmentType.DEDUCTION, "할인", null, BigDecimal.ONE, null, new Money(11_000), VatType.INCLUSIVE);

        assertThat(adjustment.getAmount()).isEqualTo(new Money(11_000));
        assertThat(adjustment.getSupplyAmount()).isEqualTo(new Money(10_000));
        assertThat(adjustment.getVatAmount()).isEqualTo(new Money(1_000));
    }

    @Test
    @DisplayName("추가 항목의 부호 있는 공급가액과 세액은 양수다")
    void additionHasPositiveSignedAmounts() {
        InvoiceAdjustment adjustment = addition(BigDecimal.ONE, 50_000, VatType.INCLUSIVE);

        assertThat(adjustment.signedSupplyAmount()).isEqualTo(new Money(45_455));
        assertThat(adjustment.signedVatAmount()).isEqualTo(new Money(4_545));
    }

    @Test
    @DisplayName("차감 항목의 부호 있는 공급가액과 세액은 음수다")
    void deductionHasNegativeSignedAmounts() {
        InvoiceAdjustment adjustment = InvoiceAdjustment.create(
                AdjustmentType.DEDUCTION, "할인", null, BigDecimal.ONE, null, new Money(11_000), VatType.INCLUSIVE);

        assertThat(adjustment.signedSupplyAmount()).isEqualTo(new Money(-10_000));
        assertThat(adjustment.signedVatAmount()).isEqualTo(new Money(-1_000));
    }

    private static InvoiceAdjustment addition(BigDecimal quantity, long unitPrice, VatType vatType) {
        return InvoiceAdjustment.create(AdjustmentType.ADDITION, "조정", null, quantity, null, new Money(unitPrice), vatType);
    }
}
