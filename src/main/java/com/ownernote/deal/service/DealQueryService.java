package com.ownernote.deal.service;

import com.ownernote.common.exception.InvalidRequestException;
import com.ownernote.deal.controller.dto.DealListItem;
import com.ownernote.deal.controller.dto.DealListResponse;
import com.ownernote.deal.controller.dto.DealSummaryResponse;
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
            throw new InvalidRequestException("month", "이번 달 다음 달은 조회할 수 없습니다.");
        }

        List<DealListItem> items = dealRepository
                .findMonthlyDeals(memberId, status, targetMonth.atDay(1).atStartOfDay(), targetMonth.plusMonths(1).atDay(1).atStartOfDay())
                .stream()
                .map(DealListItem::from)
                .toList();

        return DealListResponse.of(items);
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
