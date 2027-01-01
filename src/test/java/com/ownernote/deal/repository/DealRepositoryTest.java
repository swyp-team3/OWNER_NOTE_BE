package com.ownernote.deal.repository;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.support.DealFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class DealRepositoryTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long OTHER_MEMBER_ID = 2L;

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private DealRepository dealRepository;

    private Long businessId;
    private Long otherBusinessId;

    @BeforeEach
    void setUp() {
        businessId = businessRepository.save(Business.create(MEMBER_ID)).getBusinessId();
        otherBusinessId = businessRepository.save(Business.create(OTHER_MEMBER_ID)).getBusinessId();
    }

    @Nested
    @DisplayName("상태별 거래 수 조회")
    class CountByStatus {

        @Test
        @DisplayName("회원의 사업장에 속한 거래를 상태별로 센다")
        void countsDealsByStatusOfMemberOnly() {
            saveDeal(businessId, DealStatus.ESTIMATE_CONFIRMED, null, null);
            saveDeal(businessId, DealStatus.ESTIMATE_CONFIRMED, null, null);
            saveDeal(businessId, DealStatus.WORK_COMPLETED, null, null);
            saveDeal(otherBusinessId, DealStatus.ESTIMATE_CONFIRMED, null, null);

            var counts = dealRepository.countByStatus(MEMBER_ID);

            assertThat(counts)
                    .extracting(DealStatusCount::getStatus, DealStatusCount::getDealCount)
                    .containsExactlyInAnyOrder(
                            tuple(DealStatus.ESTIMATE_CONFIRMED, 2L),
                            tuple(DealStatus.WORK_COMPLETED, 1L));
        }

        @Test
        @DisplayName("거래가 없는 회원은 빈 목록을 받는다")
        void returnsEmptyCountsWithoutDeals() {
            saveDeal(otherBusinessId, DealStatus.ESTIMATE_CONFIRMED, null, null);

            assertThat(dealRepository.countByStatus(MEMBER_ID)).isEmpty();
        }
    }

    @Nested
    @DisplayName("작업 예정 일시 기간별 거래 수 조회")
    class CountScheduledBetween {

        @Test
        @DisplayName("작업 예정 일시가 기간 안인 거래만 센다. 시작 시각은 포함하고 끝 시각은 제외한다")
        void countsDealsScheduledWithinRange() {
            LocalDateTime from = TODAY.atStartOfDay();
            LocalDateTime to = TODAY.plusDays(1).atStartOfDay();
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, from, null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, to.minusNanos(1), null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, to, null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, from.minusNanos(1), null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, null, null);
            saveDeal(businessId, DealStatus.ESTIMATE_CONFIRMED, from.plusHours(9), null);
            saveDeal(otherBusinessId, DealStatus.WORK_IN_PROGRESS, from.plusHours(9), null);

            long count = dealRepository.countScheduledBetween(MEMBER_ID, DealStatus.WORK_IN_PROGRESS, from, to);

            assertThat(count).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("입금 예정일 기준 지난 거래 수 조회")
    class CountPaymentDueBefore {

        @Test
        @DisplayName("입금 예정일이 기준일보다 앞선 거래만 센다. 기준일 당일과 예정일이 없는 거래는 제외한다")
        void countsDealsDueBeforeDate() {
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, TODAY.minusDays(1));
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, TODAY.minusDays(30));
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, TODAY);
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, TODAY.plusDays(1));
            saveDeal(businessId, DealStatus.PAYMENT_PENDING, null, null);
            saveDeal(businessId, DealStatus.PAYMENT_COMPLETED, null, TODAY.minusDays(1));
            saveDeal(otherBusinessId, DealStatus.PAYMENT_PENDING, null, TODAY.minusDays(1));

            long count = dealRepository.countPaymentDueBefore(MEMBER_ID, DealStatus.PAYMENT_PENDING, TODAY);

            assertThat(count).isEqualTo(2);
        }
    }

    private void saveDeal(Long businessId, DealStatus status, LocalDateTime scheduledAt, LocalDate paymentDueDate) {
        dealRepository.save(DealFixture.deal(businessId, status, scheduledAt, paymentDueDate));
    }
}
