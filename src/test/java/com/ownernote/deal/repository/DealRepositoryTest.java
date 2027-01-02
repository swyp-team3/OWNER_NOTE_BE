package com.ownernote.deal.repository;

import com.ownernote.business.domain.Business;
import com.ownernote.business.repository.BusinessRepository;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.estimate.repository.EstimateSendHistoryRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.support.DealFixture;
import com.ownernote.support.EstimateFixture;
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

    @Autowired
    private EstimateRepository estimateRepository;

    @Autowired
    private EstimateSendHistoryRepository estimateSendHistoryRepository;

    private Long businessId;
    private Long otherBusinessId;

    @BeforeEach
    void setUp() {
        businessId = businessRepository.save(Business.create(MEMBER_ID)).getBusinessId();
        otherBusinessId = businessRepository.save(Business.create(OTHER_MEMBER_ID)).getBusinessId();
    }

    @Nested
    @DisplayName("회원의 거래 조회")
    class FindByDealIdAndMemberId {

        @Test
        @DisplayName("회원의 거래를 조회한다")
        void findsDealOfMember() {
            Deal deal = dealRepository.save(DealFixture.deal(businessId, DealStatus.ESTIMATE_CONFIRMED, null, null));

            assertThat(dealRepository.findByDealIdAndMemberId(deal.getDealId(), MEMBER_ID)).contains(deal);
        }

        @Test
        @DisplayName("다른 회원의 거래와 없는 거래는 조회하지 않는다")
        void excludesOthersAndMissingDeals() {
            Deal othersDeal = dealRepository.save(DealFixture.deal(otherBusinessId, DealStatus.ESTIMATE_CONFIRMED, null, null));

            assertThat(dealRepository.findByDealIdAndMemberId(othersDeal.getDealId(), MEMBER_ID)).isEmpty();
            assertThat(dealRepository.findByDealIdAndMemberId(999_999L, MEMBER_ID)).isEmpty();
        }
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
    @DisplayName("작업 예정일별 거래 수 조회")
    class CountScheduledOn {

        @Test
        @DisplayName("작업 예정일이 해당 날짜인 작업 중 거래만 센다")
        void countsDealsScheduledOnDate() {
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, TODAY, null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, TODAY, null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, TODAY.plusDays(1), null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, TODAY.minusDays(1), null);
            saveDeal(businessId, DealStatus.WORK_IN_PROGRESS, null, null);
            saveDeal(businessId, DealStatus.ESTIMATE_CONFIRMED, TODAY, null);
            saveDeal(otherBusinessId, DealStatus.WORK_IN_PROGRESS, TODAY, null);

            long count = dealRepository.countScheduledOn(MEMBER_ID, DealStatus.WORK_IN_PROGRESS, TODAY);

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

    @Nested
    @DisplayName("월별 거래 목록 조회")
    class FindMonthlyDeals {

        private static final LocalDateTime FROM = LocalDateTime.of(2026, 12, 1, 0, 0);
        private static final LocalDateTime TO = LocalDateTime.of(2027, 1, 1, 0, 0);

        @Test
        @DisplayName("견적서를 처음 보낸 시각이 기간 안인 거래만 조회한다. 시작 시각은 포함하고 끝 시각은 제외한다")
        void findsDealsFirstSentWithinRange() {
            Long atFrom = saveDealSentAt(businessId, "시작", DealStatus.ESTIMATE_SENT, FROM);
            Long beforeTo = saveDealSentAt(businessId, "끝 직전", DealStatus.ESTIMATE_SENT, TO.minusSeconds(1));
            saveDealSentAt(businessId, "끝", DealStatus.ESTIMATE_SENT, TO);
            saveDealSentAt(businessId, "시작 직전", DealStatus.ESTIMATE_SENT, FROM.minusSeconds(1));

            var rows = dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED);

            assertThat(rows).extracting(DealListRow::getDealId).containsExactlyInAnyOrder(atFrom, beforeTo);
        }

        @Test
        @DisplayName("견적서를 여러 번 보낸 거래는 가장 이른 발송 시각으로 판단하고 한 번만 조회한다")
        void usesEarliestSendTimeOnly() {
            Long resent = saveDealSentAt(businessId, "재발송", DealStatus.ESTIMATE_SENT, FROM.plusDays(1));
            sendAgain(resent, FROM.plusDays(2));
            Long firstSentBefore = saveDealSentAt(businessId, "전달 발송", DealStatus.ESTIMATE_SENT, FROM.minusDays(1));
            sendAgain(firstSentBefore, FROM.plusDays(3));

            var rows = dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED);

            assertThat(rows).extracting(DealListRow::getDealId).containsExactly(resent);
        }

        @Test
        @DisplayName("상태를 지정하면 그 상태의 거래만 조회하고 생략하면 모든 상태를 조회한다")
        void filtersByStatusWhenGiven() {
            Long sent = saveDealSentAt(businessId, "보냄", DealStatus.ESTIMATE_SENT, FROM);
            Long confirmed = saveDealSentAt(businessId, "확정", DealStatus.ESTIMATE_CONFIRMED, FROM);

            assertThat(dealRepository.findMonthlyDeals(MEMBER_ID, DealStatus.ESTIMATE_CONFIRMED, FROM, TO, EstimateStatus.CANCELED))
                    .extracting(DealListRow::getDealId).containsExactly(confirmed);
            assertThat(dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED))
                    .extracting(DealListRow::getDealId).containsExactlyInAnyOrder(sent, confirmed);
        }

        @Test
        @DisplayName("다른 회원의 거래는 조회하지 않는다")
        void excludesDealsOfOtherMembers() {
            saveDealSentAt(otherBusinessId, "남의 거래", DealStatus.ESTIMATE_SENT, FROM);

            assertThat(dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED)).isEmpty();
        }

        @Test
        @DisplayName("거래명, 상태, 고객명, 견적서 총금액을 함께 조회한다")
        void fetchesCardFields() {
            Long dealId = saveDealSentAt(businessId, "욕실 실리콘 재시공", DealStatus.ESTIMATE_SENT, FROM, "김고객", 160_000);

            var rows = dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getName()).isEqualTo("욕실 실리콘 재시공");
                assertThat(row.getStatus()).isEqualTo(DealStatus.ESTIMATE_SENT);
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getTotalAmount()).isEqualTo(new Money(160_000));
            });
        }

        @Test
        @DisplayName("상태가 최근에 바뀐 거래부터 정렬한다")
        void sortsByStatusChangedAtDescending() {
            Long oldest = saveDealStatusChangedAt(businessId, "가장 오래됨", FROM, LocalDateTime.of(2026, 12, 1, 9, 0));
            Long newest = saveDealStatusChangedAt(businessId, "가장 최근", FROM, LocalDateTime.of(2026, 12, 20, 9, 0));
            Long middle = saveDealStatusChangedAt(businessId, "중간", FROM, LocalDateTime.of(2026, 12, 10, 9, 0));

            var rows = dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED);

            assertThat(rows).extracting(DealListRow::getDealId).containsExactly(newest, middle, oldest);
        }

        @Test
        @DisplayName("상태 변경 일시를 함께 조회한다")
        void fetchesStatusChangedAt() {
            LocalDateTime changedAt = LocalDateTime.of(2026, 12, 15, 23, 30);
            saveDealStatusChangedAt(businessId, "거래", FROM, changedAt);

            var rows = dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> assertThat(row.getStatusChangedAt()).isEqualTo(changedAt));
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 제외하고 거래를 한 번만 조회한다")
        void excludesCanceledEstimates() {
            Long dealId = saveDealSentAt(businessId, "수정한 거래", DealStatus.ESTIMATE_SENT, FROM, "새 고객", 200_000);
            saveCanceledEstimate(dealId, FROM);

            var rows = dealRepository.findMonthlyDeals(MEMBER_ID, null, FROM, TO, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getCustomerName()).isEqualTo("새 고객");
                assertThat(row.getTotalAmount()).isEqualTo(new Money(200_000));
            });
        }
    }

    @Nested
    @DisplayName("상태별 작업 예정 거래 조회")
    class FindDealsByStatusOrderedBySchedule {

        @Test
        @DisplayName("지정한 상태의 거래만 조회하고 다른 회원의 거래는 제외한다")
        void findsDealsOfStatusAndMemberOnly() {
            LocalDate at = LocalDate.of(2026, 12, 28);
            Long mine = saveDealScheduled(businessId, "내 거래", DealStatus.ESTIMATE_CONFIRMED, at);
            saveDealScheduled(businessId, "다른 상태", DealStatus.WORK_IN_PROGRESS, at);
            saveDealScheduled(otherBusinessId, "남의 거래", DealStatus.ESTIMATE_CONFIRMED, at);

            var rows = dealRepository.findDealsByStatusOrderedBySchedule(MEMBER_ID, DealStatus.ESTIMATE_CONFIRMED, EstimateStatus.CANCELED);

            assertThat(rows).extracting(ScheduledDealRow::getDealId).containsExactly(mine);
        }

        @Test
        @DisplayName("작업 예정일이 빠른 순으로 정렬하고 일정 미정은 마지막에 두며 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByScheduleWithUnsetLastThenDealIdDescending() {
            Long later = saveDealScheduled(businessId, "늦음", DealStatus.ESTIMATE_CONFIRMED, LocalDate.of(2026, 12, 29));
            Long unsetLow = saveDealScheduled(businessId, "미정 1", DealStatus.ESTIMATE_CONFIRMED, null);
            Long earlier = saveDealScheduled(businessId, "빠름", DealStatus.ESTIMATE_CONFIRMED, LocalDate.of(2026, 12, 28));
            Long unsetHigh = saveDealScheduled(businessId, "미정 2", DealStatus.ESTIMATE_CONFIRMED, null);
            Long tieLow = saveDealScheduled(businessId, "동시 1", DealStatus.ESTIMATE_CONFIRMED, LocalDate.of(2026, 12, 29));

            var rows = dealRepository.findDealsByStatusOrderedBySchedule(MEMBER_ID, DealStatus.ESTIMATE_CONFIRMED, EstimateStatus.CANCELED);

            assertThat(rows).extracting(ScheduledDealRow::getDealId)
                    .containsExactly(earlier, tieLow, later, unsetHigh, unsetLow);
        }

        @Test
        @DisplayName("거래명, 고객명, 작업 예정일을 함께 조회한다")
        void fetchesCardFields() {
            LocalDate at = LocalDate.of(2026, 12, 28);
            Long dealId = saveDealScheduled(businessId, "에어컨 1대 청소", DealStatus.ESTIMATE_CONFIRMED, at, "김고객");

            var rows = dealRepository.findDealsByStatusOrderedBySchedule(MEMBER_ID, DealStatus.ESTIMATE_CONFIRMED, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getName()).isEqualTo("에어컨 1대 청소");
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getScheduledDate()).isEqualTo(at);
            });
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 제외하고 거래를 한 번만 조회한다")
        void excludesCanceledEstimates() {
            Long dealId = saveDealScheduled(businessId, "수정한 거래", DealStatus.ESTIMATE_CONFIRMED, null, "새 고객");
            saveCanceledEstimate(dealId, null);

            var rows = dealRepository.findDealsByStatusOrderedBySchedule(MEMBER_ID, DealStatus.ESTIMATE_CONFIRMED, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getCustomerName()).isEqualTo("새 고객");
            });
        }
    }

    @Nested
    @DisplayName("작업 완료 미입금 거래 조회")
    class FindWorkCompletedUnpaidDeals {

        private static final LocalDate DUE = LocalDate.of(2026, 12, 30);

        @Test
        @DisplayName("작업 완료와 청구·입금 대기 거래만 조회하고 다른 상태와 다른 회원의 거래는 제외한다")
        void findsWorkCompletedAndPaymentPendingDealsOfMemberOnly() {
            Long workCompleted = saveUnpaid(businessId, "작업 완료", DealStatus.WORK_COMPLETED, null);
            Long paymentPending = saveUnpaid(businessId, "입금 대기", DealStatus.PAYMENT_PENDING, DUE);
            saveUnpaid(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, null);
            saveUnpaid(businessId, "입금 완료", DealStatus.PAYMENT_COMPLETED, DUE);
            saveUnpaid(otherBusinessId, "남의 거래", DealStatus.PAYMENT_PENDING, DUE);

            var rows = dealRepository.findWorkCompletedUnpaidDeals(MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, EstimateStatus.CANCELED);

            assertThat(rows).extracting(WorkCompletedUnpaidDealRow::getDealId)
                    .containsExactlyInAnyOrder(workCompleted, paymentPending);
        }

        @Test
        @DisplayName("입금 예정일이 있는 거래를 상태와 관계없이 예정일이 빠른 순으로, 예정일이 없는 거래를 그 뒤에 두고 같은 값은 거래 ID가 큰 순서로 정렬한다")
        void sortsByDueDateRegardlessOfStatusThenUndated() {
            Long late = saveUnpaid(businessId, "늦음", DealStatus.PAYMENT_PENDING, DUE.plusDays(5));
            Long undecidedLow = saveUnpaid(businessId, "미정 1", DealStatus.PAYMENT_PENDING, null);
            Long early = saveUnpaid(businessId, "빠름", DealStatus.PAYMENT_PENDING, DUE);
            Long workCompletedDated = saveUnpaid(businessId, "작업 완료 1", DealStatus.WORK_COMPLETED, DUE.minusDays(10));
            Long undecidedHigh = saveUnpaid(businessId, "미정 2", DealStatus.PAYMENT_PENDING, null);
            Long tie = saveUnpaid(businessId, "동일 날짜", DealStatus.PAYMENT_PENDING, DUE);
            Long workCompletedUndated = saveUnpaid(businessId, "작업 완료 2", DealStatus.WORK_COMPLETED, null);

            var rows = dealRepository.findWorkCompletedUnpaidDeals(MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, EstimateStatus.CANCELED);

            assertThat(rows).extracting(WorkCompletedUnpaidDealRow::getDealId)
                    .containsExactly(workCompletedDated, tie, early, late, workCompletedUndated, undecidedHigh, undecidedLow);
        }

        @Test
        @DisplayName("거래명, 고객명, 상태, 입금 예정일, 견적서 합계를 함께 조회한다")
        void fetchesCardFields() {
            Long dealId = saveUnpaid(businessId, "보일러 점검", DealStatus.PAYMENT_PENDING, DUE);

            var rows = dealRepository.findWorkCompletedUnpaidDeals(MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getName()).isEqualTo("보일러 점검");
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
                assertThat(row.getPaymentDueDate()).isEqualTo(DUE);
                assertThat(row.getTotalAmount()).isEqualTo(new Money(300_000));
            });
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 제외하고 거래를 한 번만 조회한다")
        void excludesCanceledEstimates() {
            Long dealId = saveUnpaid(businessId, "수정한 거래", DealStatus.PAYMENT_PENDING, DUE);
            saveCanceledEstimate(dealId, null);

            var rows = dealRepository.findWorkCompletedUnpaidDeals(MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getTotalAmount()).isEqualTo(new Money(300_000));
            });
        }

        private Long saveUnpaid(Long businessId, String name, DealStatus status, LocalDate paymentDueDate) {
            Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, null, paymentDueDate));
            estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), "김고객", 300_000));
            return deal.getDealId();
        }
    }

    @Nested
    @DisplayName("입금 예정일이 지정한 날짜인 거래 조회")
    class FindPaymentDueDealsOn {

        @Test
        @DisplayName("작업 완료와 청구·입금 대기 거래 중 입금 예정일이 그날인 거래만 조회한다")
        void findsWorkCompletedAndPaymentPendingDealsDueOnDate() {
            Long workCompleted = saveUnpaid(businessId, "작업 완료", DealStatus.WORK_COMPLETED, TODAY);
            Long paymentPending = saveUnpaid(businessId, "입금 대기", DealStatus.PAYMENT_PENDING, TODAY);
            saveUnpaid(businessId, "어제", DealStatus.PAYMENT_PENDING, TODAY.minusDays(1));
            saveUnpaid(businessId, "내일", DealStatus.PAYMENT_PENDING, TODAY.plusDays(1));
            saveUnpaid(businessId, "예정일 미정", DealStatus.PAYMENT_PENDING, null);
            saveUnpaid(businessId, "작업 중", DealStatus.WORK_IN_PROGRESS, TODAY);
            saveUnpaid(businessId, "입금 완료", DealStatus.PAYMENT_COMPLETED, TODAY);

            var rows = dealRepository.findPaymentDueDealsOn(
                    MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).extracting(WorkCompletedUnpaidDealRow::getDealId)
                    .containsExactlyInAnyOrder(workCompleted, paymentPending);
        }

        @Test
        @DisplayName("다른 회원의 거래는 제외한다")
        void excludesDealsOfOtherMembers() {
            Long mine = saveUnpaid(businessId, "내 거래", DealStatus.PAYMENT_PENDING, TODAY);
            saveUnpaid(otherBusinessId, "남의 거래", DealStatus.PAYMENT_PENDING, TODAY);

            var rows = dealRepository.findPaymentDueDealsOn(
                    MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).extracting(WorkCompletedUnpaidDealRow::getDealId).containsExactly(mine);
        }

        @Test
        @DisplayName("거래 ID가 큰 순서로 정렬한다")
        void sortsByDealIdDescending() {
            Long first = saveUnpaid(businessId, "첫째", DealStatus.PAYMENT_PENDING, TODAY);
            Long second = saveUnpaid(businessId, "둘째", DealStatus.WORK_COMPLETED, TODAY);
            Long third = saveUnpaid(businessId, "셋째", DealStatus.PAYMENT_PENDING, TODAY);

            var rows = dealRepository.findPaymentDueDealsOn(
                    MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).extracting(WorkCompletedUnpaidDealRow::getDealId).containsExactly(third, second, first);
        }

        @Test
        @DisplayName("거래명, 고객명, 상태, 입금 예정일, 견적서 합계를 함께 조회한다")
        void fetchesCardFields() {
            Long dealId = saveUnpaid(businessId, "보일러 점검", DealStatus.PAYMENT_PENDING, TODAY);

            var rows = dealRepository.findPaymentDueDealsOn(
                    MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getName()).isEqualTo("보일러 점검");
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
                assertThat(row.getPaymentDueDate()).isEqualTo(TODAY);
                assertThat(row.getTotalAmount()).isEqualTo(new Money(300_000));
            });
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 제외하고 거래를 한 번만 조회한다")
        void excludesCanceledEstimates() {
            Long dealId = saveUnpaid(businessId, "수정한 거래", DealStatus.PAYMENT_PENDING, TODAY);
            saveCanceledEstimate(dealId, null);

            var rows = dealRepository.findPaymentDueDealsOn(
                    MEMBER_ID, DealStatus.PAYMENT_PENDING, DealStatus.WORK_COMPLETED, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getTotalAmount()).isEqualTo(new Money(300_000));
            });
        }

        private Long saveUnpaid(Long businessId, String name, DealStatus status, LocalDate paymentDueDate) {
            Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, null, paymentDueDate));
            estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), "김고객", 300_000));
            return deal.getDealId();
        }
    }

    @Nested
    @DisplayName("작업 예정일이 지정한 날짜인 거래 조회")
    class FindScheduledDealsOn {

        @Test
        @DisplayName("지정한 상태이고 작업 예정일이 그날인 거래만 조회한다")
        void findsDealsOfStatusScheduledOnDate() {
            Long today = saveDealScheduled(businessId, "오늘", DealStatus.WORK_IN_PROGRESS, TODAY);
            saveDealScheduled(businessId, "어제", DealStatus.WORK_IN_PROGRESS, TODAY.minusDays(1));
            saveDealScheduled(businessId, "내일", DealStatus.WORK_IN_PROGRESS, TODAY.plusDays(1));
            saveDealScheduled(businessId, "일정 미정", DealStatus.WORK_IN_PROGRESS, null);
            saveDealScheduled(businessId, "견적 확정", DealStatus.ESTIMATE_CONFIRMED, TODAY);
            saveDealScheduled(businessId, "작업 완료", DealStatus.WORK_COMPLETED, TODAY);

            var rows = dealRepository.findScheduledDealsOn(
                    MEMBER_ID, DealStatus.WORK_IN_PROGRESS, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).extracting(ScheduledDealRow::getDealId).containsExactly(today);
        }

        @Test
        @DisplayName("다른 회원의 거래는 제외한다")
        void excludesDealsOfOtherMembers() {
            Long mine = saveDealScheduled(businessId, "내 거래", DealStatus.WORK_IN_PROGRESS, TODAY);
            saveDealScheduled(otherBusinessId, "남의 거래", DealStatus.WORK_IN_PROGRESS, TODAY);

            var rows = dealRepository.findScheduledDealsOn(
                    MEMBER_ID, DealStatus.WORK_IN_PROGRESS, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).extracting(ScheduledDealRow::getDealId).containsExactly(mine);
        }

        @Test
        @DisplayName("거래 ID가 큰 순서로 정렬한다")
        void sortsByDealIdDescending() {
            Long first = saveDealScheduled(businessId, "첫째", DealStatus.WORK_IN_PROGRESS, TODAY);
            Long second = saveDealScheduled(businessId, "둘째", DealStatus.WORK_IN_PROGRESS, TODAY);

            var rows = dealRepository.findScheduledDealsOn(
                    MEMBER_ID, DealStatus.WORK_IN_PROGRESS, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).extracting(ScheduledDealRow::getDealId).containsExactly(second, first);
        }

        @Test
        @DisplayName("거래명, 고객명, 작업 예정일을 함께 조회한다")
        void fetchesCardFields() {
            Long dealId = saveDealScheduled(businessId, "보일러 점검", DealStatus.WORK_IN_PROGRESS, TODAY, "김고객");

            var rows = dealRepository.findScheduledDealsOn(
                    MEMBER_ID, DealStatus.WORK_IN_PROGRESS, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getName()).isEqualTo("보일러 점검");
                assertThat(row.getCustomerName()).isEqualTo("김고객");
                assertThat(row.getScheduledDate()).isEqualTo(TODAY);
            });
        }

        @Test
        @DisplayName("수정으로 취소된 견적서는 제외하고 거래를 한 번만 조회한다")
        void excludesCanceledEstimates() {
            Long dealId = saveDealScheduled(businessId, "수정한 거래", DealStatus.WORK_IN_PROGRESS, TODAY, "김고객");
            saveCanceledEstimate(dealId, null);

            var rows = dealRepository.findScheduledDealsOn(
                    MEMBER_ID, DealStatus.WORK_IN_PROGRESS, TODAY, EstimateStatus.CANCELED);

            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getDealId()).isEqualTo(dealId);
                assertThat(row.getCustomerName()).isEqualTo("김고객");
            });
        }
    }

    private Long saveDealScheduled(Long businessId, String name, DealStatus status, LocalDate scheduledDate) {
        return saveDealScheduled(businessId, name, status, scheduledDate, "고객");
    }

    private Long saveDealScheduled(
            Long businessId,
            String name,
            DealStatus status,
            LocalDate scheduledDate,
            String customerName
    ) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, scheduledDate, null));
        estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), customerName, 100_000));
        return deal.getDealId();
    }

    private Long saveDealSentAt(Long businessId, String name, DealStatus status, LocalDateTime sentAt) {
        return saveDealSentAt(businessId, name, status, sentAt, "고객", 100_000);
    }

    private Long saveDealSentAt(
            Long businessId,
            String name,
            DealStatus status,
            LocalDateTime sentAt,
            String customerName,
            long totalAmount
    ) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, status, null, null));
        Estimate estimate = estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), customerName, totalAmount));
        estimateSendHistoryRepository.save(EstimateFixture.sendHistory(estimate.getEstimateId(), sentAt));
        return deal.getDealId();
    }

    private Long saveDealStatusChangedAt(Long businessId, String name, LocalDateTime sentAt, LocalDateTime statusChangedAt) {
        Deal deal = dealRepository.save(DealFixture.deal(businessId, name, DealStatus.ESTIMATE_SENT, null, null, statusChangedAt));
        Estimate estimate = estimateRepository.save(EstimateFixture.estimate(deal.getDealId(), "고객", 100_000));
        estimateSendHistoryRepository.save(EstimateFixture.sendHistory(estimate.getEstimateId(), sentAt));
        return deal.getDealId();
    }

    private void saveCanceledEstimate(Long dealId, LocalDateTime sentAt) {
        Estimate canceled = estimateRepository.save(EstimateFixture.canceledEstimate(dealId, "옛 고객", 50_000));
        if (sentAt != null) {
            estimateSendHistoryRepository.save(EstimateFixture.sendHistory(canceled.getEstimateId(), sentAt));
        }
    }

    private void sendAgain(Long dealId, LocalDateTime sentAt) {
        Estimate estimate = estimateRepository.findAll().stream()
                .filter(found -> found.getDealId().equals(dealId))
                .findFirst()
                .orElseThrow();
        estimateSendHistoryRepository.save(EstimateFixture.sendHistory(estimate.getEstimateId(), sentAt));
    }

    private void saveDeal(Long businessId, DealStatus status, LocalDate scheduledDate, LocalDate paymentDueDate) {
        dealRepository.save(DealFixture.deal(businessId, status, scheduledDate, paymentDueDate));
    }
}
