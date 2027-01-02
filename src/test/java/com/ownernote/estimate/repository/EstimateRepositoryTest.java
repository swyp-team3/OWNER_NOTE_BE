package com.ownernote.estimate.repository;

import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.global.domain.Money;
import com.ownernote.support.DealFixture;
import com.ownernote.support.EstimateFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EstimateRepositoryTest {

    private static final Long DEAL_ID = 1L;

    @Autowired
    private EstimateRepository estimateRepository;

    @Autowired
    private DealRepository dealRepository;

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

    @Test
    @DisplayName("사업장에서 그날 끝 번호가 가장 큰 견적번호를 찾고 다른 사업장과 다른 날짜는 제외한다")
    void findsLastEstimateNumberOfBusiness() {
        saveEstimate(1L, "Q-20261221-999");
        saveEstimate(1L, "Q-20261221-1000");
        saveEstimate(1L, "Q-20261222-1001");
        saveEstimate(2L, "Q-20261221-1002");

        assertThat(estimateRepository.findLastEstimateNumber(1L, "Q-20261221-")).contains("Q-20261221-1000");
        assertThat(estimateRepository.findLastEstimateNumber(3L, "Q-20261221-")).isEmpty();
    }

    private void saveEstimate(Long businessId, String estimateNumber) {
        Long dealId = dealRepository.save(DealFixture.deal(businessId, DealStatus.ESTIMATE_SENT, null, null)).getDealId();
        Estimate estimate = EstimateFixture.estimate(dealId, null, 1_000);
        ReflectionTestUtils.setField(estimate, "estimateNumber", estimateNumber);
        estimateRepository.save(estimate);
    }
}
