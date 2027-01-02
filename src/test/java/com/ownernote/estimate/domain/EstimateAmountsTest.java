package com.ownernote.estimate.domain;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.estimate.exception.EstimateErrorCode;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EstimateAmountsTest {

    private static final long MAX_AMOUNT = 9_007_199_254_740_991L;

    @ParameterizedTest
    @CsvSource({
            "EXCLUSIVE,      100000, 100000, 10000, 110000",
            "INCLUSIVE,      110000, 100000, 10000, 110000",
            "NOT_APPLICABLE, 100000, 100000, 0,     100000",
            // 1원 미만 반올림: 세액 0.5원은 1원, 0.4원은 0원
            "EXCLUSIVE,      5,      5,      1,     6",
            "EXCLUSIVE,      4,      4,      0,     4",
            // 100000 / 1.1 = 90909.09...
            "INCLUSIVE,      100000, 90909,  9091,  100000"
    })
    @DisplayName("부가세 방식에 따라 공급가액, 세액, 합계를 계산한다")
    void calculatesAmountsByVatType(VatType vatType, long unitPrice, long supply, long vat, long total) {
        EstimateAmounts amounts = EstimateAmounts.calculate(List.of(item("1", unitPrice, vatType)), DepositType.NONE, null);

        assertThat(amounts).isEqualTo(
                new EstimateAmounts(new Money(supply), new Money(vat), new Money(total), Money.ZERO));
    }

    @Test
    @DisplayName("품목마다 수량과 단가를 곱해 반올림한 뒤 더한다")
    void roundsEachLineBeforeSumming() {
        // 0.5 x 1 = 0.5원이 품목마다 1원으로 반올림된다
        List<EstimateItem> items = List.of(
                item("0.5", 1, VatType.NOT_APPLICABLE),
                item("0.5", 1, VatType.NOT_APPLICABLE),
                item("1.5", 10_000, VatType.NOT_APPLICABLE));

        EstimateAmounts amounts = EstimateAmounts.calculate(items, DepositType.NONE, null);

        assertThat(amounts.totalAmount()).isEqualTo(new Money(15_002));
    }

    @Test
    @DisplayName("품목마다 부가세 유형이 다르면 각 유형으로 계산한 금액을 더한다")
    void calculatesMixedVatTypes() {
        EstimateAmounts amounts = EstimateAmounts.calculate(
                List.of(
                        item("1", 100_000, VatType.EXCLUSIVE),
                        item("1", 110_000, VatType.INCLUSIVE),
                        item("1", 50_000, VatType.NOT_APPLICABLE)),
                DepositType.PERCENT_50,
                null);

        assertThat(amounts).isEqualTo(new EstimateAmounts(
                new Money(250_000), new Money(20_000), new Money(270_000), new Money(135_000)));
    }

    @Test
    @DisplayName("부가세는 품목마다 계산해 반올림한 뒤 더한다")
    void roundsVatOfEachItem() {
        // 별도: 세액 0.5원이 품목마다 1원이 된다. 모두 더한 뒤 반올림하면 1원이다.
        EstimateAmounts exclusive = EstimateAmounts.calculate(
                List.of(item("1", 5, VatType.EXCLUSIVE), item("1", 5, VatType.EXCLUSIVE)), DepositType.NONE, null);
        // 포함: 공급가액 4.5...원이 품목마다 5원이 된다. 모두 더한 뒤 나누면 9원이다.
        EstimateAmounts inclusive = EstimateAmounts.calculate(
                List.of(item("1", 5, VatType.INCLUSIVE), item("1", 5, VatType.INCLUSIVE)), DepositType.NONE, null);

        assertThat(exclusive).isEqualTo(new EstimateAmounts(new Money(10), new Money(2), new Money(12), Money.ZERO));
        assertThat(inclusive).isEqualTo(new EstimateAmounts(new Money(10), Money.ZERO, new Money(10), Money.ZERO));
    }

    @ParameterizedTest
    @CsvSource({
            "NONE,       0",
            "PERCENT_30, 33002",
            "PERCENT_50, 55003",
            "FULL,       110005"
    })
    @DisplayName("계약금은 부가세를 더한 합계를 기준으로 계산하고 반올림한다")
    void calculatesDepositFromTotal(DepositType depositType, long deposit) {
        // 합계 110005원: 30%는 33001.5원, 50%는 55002.5원
        EstimateAmounts amounts = EstimateAmounts.calculate(List.of(item("1", 110_005, VatType.INCLUSIVE)), depositType, null);

        assertThat(amounts.depositAmount()).isEqualTo(new Money(deposit));
    }

    @Test
    @DisplayName("계약금을 직접 입력하지 않으면 함께 받은 금액은 사용하지 않는다")
    void ignoresCustomDepositForOtherTypes() {
        EstimateAmounts amounts = EstimateAmounts.calculate(
                List.of(item("1", 100_000, VatType.NOT_APPLICABLE)), DepositType.NONE, new Money(50_000));

        assertThat(amounts.depositAmount()).isEqualTo(Money.ZERO);
    }

    @Test
    @DisplayName("직접 입력한 계약금은 합계와 같을 때까지 허용한다")
    void allowsCustomDepositUpToTotal() {
        List<EstimateItem> items = List.of(item("1", 100_000, VatType.EXCLUSIVE));

        assertThat(EstimateAmounts.calculate(items, DepositType.CUSTOM, new Money(110_000)).depositAmount())
                .isEqualTo(new Money(110_000));
        assertThatThrownBy(() -> EstimateAmounts.calculate(items, DepositType.CUSTOM, new Money(110_001)))
                .isInstanceOfSatisfying(BusinessException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(EstimateErrorCode.DEPOSIT_EXCEEDS_TOTAL);
                    assertThat(exception.getDetails())
                            .containsExactly(new FieldError("depositAmount", FieldErrorCode.INVALID_VALUE));
                });
    }

    @Test
    @DisplayName("합계가 최대 금액을 넘으면 견적을 계산할 수 없다")
    void rejectsTotalOverLimit() {
        assertThat(EstimateAmounts.calculate(
                List.of(item("1", MAX_AMOUNT, VatType.NOT_APPLICABLE)), DepositType.NONE, null)
                .totalAmount()).isEqualTo(new Money(MAX_AMOUNT));

        assertInvalidEstimate(item("1", MAX_AMOUNT, VatType.NOT_APPLICABLE), item("1", 1, VatType.NOT_APPLICABLE));
        assertInvalidEstimate(item("1", MAX_AMOUNT, VatType.NOT_APPLICABLE), item("1", 1, VatType.EXCLUSIVE));
        assertInvalidEstimate(item("1", MAX_AMOUNT, VatType.EXCLUSIVE));
        assertInvalidEstimate(item("999999999.9", MAX_AMOUNT, VatType.NOT_APPLICABLE));
    }

    private void assertInvalidEstimate(EstimateItem... items) {
        assertThatThrownBy(() -> EstimateAmounts.calculate(List.of(items), DepositType.NONE, null))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(EstimateErrorCode.INVALID_ESTIMATE));
    }

    private EstimateItem item(String quantity, long unitPrice, VatType vatType) {
        return EstimateItem.create(null, "에어컨 청소", new BigDecimal(quantity), null, new Money(unitPrice), vatType, 1);
    }
}
