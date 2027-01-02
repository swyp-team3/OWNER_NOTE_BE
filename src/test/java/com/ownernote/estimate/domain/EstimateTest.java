package com.ownernote.estimate.domain;

import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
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
}
