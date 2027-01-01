package com.ownernote.deal.service;

import com.ownernote.deal.controller.dto.DealSummaryResponse;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.deal.repository.DealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DealQueryService {

    private final DealRepository dealRepository;
    private final Clock clock;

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
