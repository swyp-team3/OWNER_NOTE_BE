package com.ownernote.support;

import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 원하는 상태의 거래를 상태 전이 메서드로 만든다.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DealFixture {

    private static final LocalDateTime TRANSITION_AT = LocalDateTime.of(2026, 12, 1, 9, 0);

    public static Deal deal(Long businessId, DealStatus status, LocalDate scheduledDate, LocalDate paymentDueDate) {
        return deal(businessId, "거래", status, scheduledDate, paymentDueDate);
    }

    public static Deal deal(
            Long businessId,
            String name,
            DealStatus status,
            LocalDate scheduledDate,
            LocalDate paymentDueDate
    ) {
        return deal(businessId, name, status, scheduledDate, paymentDueDate, TRANSITION_AT);
    }

    /**
     * 모든 상태 전이를 changedAt에 한 것으로 만들어 마지막 상태 변경 일시가 changedAt이 된다.
     */
    public static Deal deal(
            Long businessId,
            String name,
            DealStatus status,
            LocalDate scheduledDate,
            LocalDate paymentDueDate,
            LocalDateTime changedAt
    ) {
        Deal deal = Deal.create(businessId, null, name, scheduledDate, paymentDueDate, UUID.randomUUID().toString(), UUID.randomUUID().toString(), changedAt);
        advanceTo(deal, status, changedAt);
        return deal;
    }

    private static void advanceTo(Deal deal, DealStatus status, LocalDateTime at) {
        switch (status) {
            case ESTIMATE_SENT -> {
            }
            case ESTIMATE_VIEWED -> deal.viewEstimate(at);
            case ESTIMATE_CONFIRMED -> deal.confirmEstimate(at);
            case WORK_IN_PROGRESS -> {
                deal.confirmEstimate(at);
                deal.confirmWork(at);
            }
            case WORK_COMPLETED -> {
                deal.confirmEstimate(at);
                deal.confirmWork(at);
                deal.completeWork(at);
            }
            case PAYMENT_PENDING -> {
                deal.confirmEstimate(at);
                deal.confirmWork(at);
                deal.completeWork(at);
                deal.skipInvoice(at);
            }
            case PAYMENT_COMPLETED -> {
                deal.confirmEstimate(at);
                deal.confirmWork(at);
                deal.completeWork(at);
                deal.skipInvoice(at);
                deal.completePayment(at);
            }
        }
    }
}
