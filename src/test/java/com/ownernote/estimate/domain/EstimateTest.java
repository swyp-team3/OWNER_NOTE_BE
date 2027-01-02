package com.ownernote.estimate.domain;

import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EstimateTest {

    @Test
    @DisplayName("견적서를 만들면 발송 상태이고 품목이 견적서에 연결된다")
    void createsSentEstimateWithItems() {
        EstimateItem item = EstimateItem.create(null, "도배", BigDecimal.ONE, "식", new Money(100_000), VatType.EXCLUSIVE, 1);

        Estimate estimate = Estimate.builder().items(List.of(item)).build();

        assertThat(estimate.getStatus()).isEqualTo(EstimateStatus.SENT);
        assertThat(estimate.getItems()).containsExactly(item);
        assertThat(item.getEstimate()).isSameAs(estimate);
    }

    @Test
    @DisplayName("남은 돈은 견적서 합계에 조정 금액을 더하고 받은 돈을 뺀 값이다")
    void calculatesRemainingAmount() {
        Estimate estimate = Estimate.builder()
                .totalAmount(new Money(300_000))
                .items(List.of(EstimateItem.create(null, "도배", BigDecimal.ONE, "식", new Money(300_000), VatType.EXCLUSIVE, 1)))
                .build();

        assertThat(estimate.remainingAmount(Money.ZERO, new Money(100_000))).isEqualTo(new Money(200_000));
        assertThat(estimate.remainingAmount(new Money(50_000), new Money(100_000))).isEqualTo(new Money(250_000));
        assertThat(estimate.remainingAmount(Money.ZERO, new Money(300_000))).isEqualTo(Money.ZERO);
        assertThat(Estimate.remainingAmount(new Money(300_000), new Money(-20_000), Money.ZERO)).isEqualTo(new Money(280_000));
    }

    @Test
    @DisplayName("품목이 없으면 견적서를 만들 수 없다")
    void rejectsEstimateWithoutItems() {
        assertThatThrownBy(() -> Estimate.builder().items(List.of()).build())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Nested
    @DisplayName("계약금 충당액")
    class DepositCoveredAmounts {

        @Test
        @DisplayName("입금을 순서대로 쌓으며 계약금을 먼저 채우고 초과분은 계약금이 아니다")
        void coversDepositInPaymentOrder() {
            Estimate estimate = estimateWithDeposit(50_000);

            assertThat(estimate.depositCoveredAmounts(moneys(30_000, 40_000, 100_000)))
                    .containsExactly(new Money(30_000), new Money(20_000), Money.ZERO);
        }

        @Test
        @DisplayName("계약금과 같은 금액이 한 번에 들어오면 전부 계약금이다")
        void coversExactDeposit() {
            assertThat(estimateWithDeposit(50_000).depositCoveredAmounts(moneys(50_000, 10_000)))
                    .containsExactly(new Money(50_000), Money.ZERO);
        }

        @Test
        @DisplayName("계약금보다 많이 들어오면 계약금만큼만 충당한다")
        void coversOnlyDepositWhenPaidMore() {
            assertThat(estimateWithDeposit(50_000).depositCoveredAmounts(moneys(120_000)))
                    .containsExactly(new Money(50_000));
        }

        @Test
        @DisplayName("계약금이 없거나 입금이 없으면 충당액이 없다")
        void coversNothingWithoutDepositOrPayments() {
            assertThat(estimateWithDeposit(0).depositCoveredAmounts(moneys(30_000))).containsExactly(Money.ZERO);
            assertThat(estimateWithDeposit(50_000).depositCoveredAmounts(List.of())).isEmpty();
        }

        @Test
        @DisplayName("입금을 쌓다가 계약금이 모두 채워지는 입금의 위치를 돌려준다")
        void findsPaymentThatCompletesDeposit() {
            assertThat(estimateWithDeposit(50_000).depositCompletedIndex(moneys(30_000, 40_000, 100_000)))
                    .hasValue(1);
            assertThat(estimateWithDeposit(50_000).depositCompletedIndex(moneys(50_000, 10_000)))
                    .hasValue(0);
            assertThat(estimateWithDeposit(50_000).depositCompletedIndex(moneys(120_000)))
                    .hasValue(0);
        }

        @Test
        @DisplayName("계약금을 아직 다 채우지 못했으면 위치가 없다")
        void hasNoCompletionWhenDepositIsNotFilled() {
            assertThat(estimateWithDeposit(50_000).depositCompletedIndex(moneys(30_000, 10_000))).isEmpty();
            assertThat(estimateWithDeposit(50_000).depositCompletedIndex(List.of())).isEmpty();
        }

        @Test
        @DisplayName("계약금이 0원이면 입금이 있어도 위치가 없다")
        void hasNoCompletionWhenDepositIsZero() {
            assertThat(estimateWithDeposit(0).depositCompletedIndex(moneys(30_000))).isEmpty();
        }

        private Estimate estimateWithDeposit(long depositAmount) {
            return Estimate.builder()
                    .depositAmount(new Money(depositAmount))
                    .items(List.of(EstimateItem.create(null, "도배", BigDecimal.ONE, "식", new Money(300_000), VatType.EXCLUSIVE, 1)))
                    .build();
        }

        private List<Money> moneys(long... amounts) {
            return Arrays.stream(amounts).mapToObj(Money::new).toList();
        }
    }
}
