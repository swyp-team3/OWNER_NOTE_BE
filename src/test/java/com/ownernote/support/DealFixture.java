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

    public static Deal deal(Long businessId, DealStatus status, LocalDateTime scheduledAt, LocalDate paymentDueDate) {
        return deal(businessId, "거래", status, scheduledAt, paymentDueDate);
    }

    public static Deal deal(
            Long businessId,
            String name,
            DealStatus status,
            LocalDateTime scheduledAt,
            LocalDate paymentDueDate
    ) {
        Deal deal = Deal.create(businessId, null, name, scheduledAt, paymentDueDate, UUID.randomUUID().toString());
        advanceTo(deal, status);
        return deal;
    }

    private static void advanceTo(Deal deal, DealStatus status) {
        switch (status) {
            case ESTIMATE_SENT -> {
            }
            case ESTIMATE_VIEWED -> throw new UnsupportedOperationException("ESTIMATE_VIEWED로 바꾸는 전이 메서드가 아직 없다.");
            case ESTIMATE_CONFIRMED -> deal.confirmEstimate();
            case WORK_IN_PROGRESS -> {
                deal.confirmEstimate();
                deal.confirmWork(TRANSITION_AT);
            }
            case WORK_COMPLETED -> {
                deal.confirmEstimate();
                deal.confirmWork(TRANSITION_AT);
                deal.completeWork(TRANSITION_AT);
            }
            case PAYMENT_PENDING -> {
                deal.confirmEstimate();
                deal.confirmWork(TRANSITION_AT);
                deal.completeWork(TRANSITION_AT);
                deal.skipInvoice();
            }
            case PAYMENT_COMPLETED -> {
                deal.confirmEstimate();
                deal.confirmWork(TRANSITION_AT);
                deal.completeWork(TRANSITION_AT);
                deal.skipInvoice();
                deal.completePayment();
            }
        }
    }
}
