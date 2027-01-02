package com.ownernote.deal.service;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.controller.dto.ConfirmWorkResponse;
import com.ownernote.deal.controller.dto.WorkScheduleResponse;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class DealCommandService {

    private final DealRepository dealRepository;
    private final Clock clock;

    public ConfirmWorkResponse confirmWork(Long memberId, Long dealId) {
        Deal deal = findDeal(memberId, dealId);

        deal.confirmWork(LocalDateTime.now(clock));

        return ConfirmWorkResponse.from(deal, clock.getZone());
    }

    public WorkScheduleResponse changeWorkSchedule(Long memberId, Long dealId, OffsetDateTime workScheduledAt) {
        Deal deal = findDeal(memberId, dealId);

        deal.changeWorkSchedule(workScheduledAt.atZoneSameInstant(clock.getZone()).toLocalDateTime());

        return WorkScheduleResponse.from(deal, clock.getZone());
    }

    private Deal findDeal(Long memberId, Long dealId) {
        return dealRepository.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));
    }
}
