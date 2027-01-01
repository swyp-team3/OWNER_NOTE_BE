package com.ownernote.deal.service;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.controller.dto.DealListItem;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListItem;
import com.ownernote.deal.controller.dto.EstimateConfirmedDealListResponse;
import com.ownernote.deal.controller.dto.WorkInProgressDealListItem;
import com.ownernote.deal.controller.dto.WorkInProgressDealListResponse;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DealQueryService {

    private final DealRepository dealRepository;
    private final Clock clock;

    public DealListResponse getDeals(Long memberId, YearMonth month, DealStatus status) {
        YearMonth thisMonth = YearMonth.now(clock);
        YearMonth targetMonth = month == null ? thisMonth : month;
        if (targetMonth.isAfter(thisMonth)) {
            throw new BusinessException(
                    CommonErrorCode.VALIDATION_FAILED,
                    List.of(new FieldError("month", FieldErrorCode.INVALID_VALUE)));
        }

        List<DealListItem> items = dealRepository
                .findMonthlyDeals(memberId, status, targetMonth.atDay(1).atStartOfDay(), targetMonth.plusMonths(1).atDay(1).atStartOfDay())
                .stream()
                .map(DealListItem::from)
                .toList();

        return DealListResponse.of(items);
    }

    public EstimateConfirmedDealListResponse getEstimateConfirmedDeals(Long memberId) {
        List<EstimateConfirmedDealListItem> items = dealRepository
                .findDealsByStatusOrderedBySchedule(memberId, DealStatus.ESTIMATE_CONFIRMED)
                .stream()
                .map(row -> EstimateConfirmedDealListItem.of(row, clock.getZone()))
                .toList();

        return EstimateConfirmedDealListResponse.of(items);
    }

    public WorkInProgressDealListResponse getWorkInProgressDeals(Long memberId) {
        List<WorkInProgressDealListItem> items = dealRepository
                .findDealsByStatusOrderedBySchedule(memberId, DealStatus.WORK_IN_PROGRESS)
                .stream()
                .map(row -> WorkInProgressDealListItem.of(row, clock.getZone()))
                .toList();

        return WorkInProgressDealListResponse.of(items);
    }

    public DealSummaryResponse getSummary(Long memberId) {
        LocalDate today = LocalDate.now(clock);

        Map<DealStatus, Long> countsByStatus = new EnumMap<>(DealStatus.class);
        dealRepository.countByStatus(memberId)
                .forEach(count -> countsByStatus.put(count.getStatus(), count.getDealCount()));

        long scheduledTodayCount = dealRepository.countScheduledBetween(
                memberId, DealStatus.WORK_IN_PROGRESS, today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        long overdueCount = dealRepository.countPaymentDueBefore(memberId, DealStatus.PAYMENT_PENDING, today);

        return DealSummaryResponse.of(countsByStatus, scheduledTodayCount, overdueCount);
    }
}
