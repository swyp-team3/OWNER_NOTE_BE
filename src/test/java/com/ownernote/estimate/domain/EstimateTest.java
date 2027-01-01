package com.ownernote.estimate.domain;

import com.ownernote.global.domain.Money;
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
        EstimateItem item = EstimateItem.create(null, "도배", BigDecimal.ONE, "식", new Money(100_000), 1);

        Estimate estimate = Estimate.builder().items(List.of(item)).build();

        assertThat(estimate.getStatus()).isEqualTo(EstimateStatus.SENT);
        assertThat(estimate.getItems()).containsExactly(item);
        assertThat(item.getEstimate()).isSameAs(estimate);
    }

    @Test
    @DisplayName("품목이 없으면 견적서를 만들 수 없다")
    void rejectsEstimateWithoutItems() {
        assertThatThrownBy(() -> Estimate.builder().items(List.of()).build())
                .isInstanceOf(IllegalArgumentException.class);
    }
}
