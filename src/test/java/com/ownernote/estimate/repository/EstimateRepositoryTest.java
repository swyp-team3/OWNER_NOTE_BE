package com.ownernote.estimate.repository;

import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.global.domain.Money;
import com.ownernote.support.EstimateFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EstimateRepositoryTest {

    private static final Long DEAL_ID = 1L;

    @Autowired
    private EstimateRepository estimateRepository;

    @Test
    @DisplayName("수정으로 취소된 견적서를 제외한 거래의 현재 견적서를 조회한다")
    void findsCurrentEstimateOfDeal() {
        estimateRepository.save(EstimateFixture.canceledEstimate(DEAL_ID, "김고객", 999_000));
        estimateRepository.save(EstimateFixture.estimate(DEAL_ID, "김고객", 300_000));
        estimateRepository.save(EstimateFixture.estimate(2L, "이고객", 500_000));

        assertThat(estimateRepository.findByDealIdAndStatusNot(DEAL_ID, EstimateStatus.CANCELED))
                .map(Estimate::getTotalAmount)
                .contains(new Money(300_000));
    }

    @Test
    @DisplayName("견적서가 없는 거래는 빈 값을 반환한다")
    void returnsEmptyWithoutEstimate() {
        assertThat(estimateRepository.findByDealIdAndStatusNot(DEAL_ID, EstimateStatus.CANCELED)).isEmpty();
    }
}
