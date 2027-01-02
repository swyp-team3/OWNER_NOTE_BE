package com.ownernote.deal.service;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.CommonErrorCode;
import com.ownernote.deal.controller.dto.CompleteWorkResponse;
import com.ownernote.deal.controller.dto.ConfirmWorkResponse;
import com.ownernote.deal.controller.dto.WorkScheduleResponse;
import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.repository.DealRepository;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.repository.EstimateRepository;
import com.ownernote.global.domain.Money;
import com.ownernote.payment.repository.PaymentAmountRow;
import com.ownernote.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class DealCommandService {

    private final DealRepository dealRepository;
    private final EstimateRepository estimateRepository;
    private final PaymentRepository paymentRepository;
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

    public CompleteWorkResponse completeWork(Long memberId, Long dealId) {
        Deal deal = findDeal(memberId, dealId);
        Money receivedAmount = sumReceivedAmount(dealId);
        Money remainingAmount = findEstimate(dealId).remainingAmount(Money.ZERO, receivedAmount);

        deal.completeWork(LocalDateTime.now(clock), remainingAmount);

        return CompleteWorkResponse.of(deal, receivedAmount, remainingAmount, clock.getZone());
    }

    private Deal findDeal(Long memberId, Long dealId) {
        return dealRepository.findByDealIdAndMemberId(dealId, memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.RESOURCE_NOT_FOUND));
    }

    private Estimate findEstimate(Long dealId) {
        return estimateRepository.findByDealIdAndStatusNot(dealId, EstimateStatus.CANCELED)
                .orElseThrow(() -> new IllegalStateException("거래에 유효한 견적서가 없습니다. dealId=" + dealId));
    }

    private Money sumReceivedAmount(Long dealId) {
        return Money.sum(paymentRepository.findAmountsByDealIds(List.of(dealId)).stream()
                .map(PaymentAmountRow::getAmount)
                .toList());
    }
}
